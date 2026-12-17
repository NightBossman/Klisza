use ring::digest::Context;
use std::{
    fs::File,
    io::{self, BufWriter, Write},
    sync::{
        Arc,
        atomic::{AtomicBool, Ordering},
        mpsc::{self, Receiver, SyncSender},
    },
    thread::{self, JoinHandle},
};

const FRAME_BYTES: usize = 1024 * 1024;
const WRITE_BYTES: usize = 64 * 1024;
const INLINE_LIMIT: u64 = 256 * 1024;

struct Frame {
    bytes: Vec<u8>,
    flushed: Option<SyncSender<io::Result<()>>>,
}

struct InlineOutput {
    output: Option<BufWriter<File>>,
    hash: Option<Context>,
    discard: bool,
}

struct ThreadedOutput {
    sender: Option<SyncSender<Frame>>,
    worker: Option<JoinHandle<io::Result<Context>>>,
    pending: Vec<u8>,
    recycled: Receiver<Vec<u8>>,
    frame_bytes: usize,
    aborted: Arc<AtomicBool>,
}

enum Mode {
    Inline(InlineOutput),
    Threaded(ThreadedOutput),
}

pub(super) struct ChunkOutput {
    mode: Mode,
}

impl ChunkOutput {
    #[cfg(test)]
    pub fn new(file: File, hash: Context) -> io::Result<Self> {
        Self::with_remaining(file, hash, u64::MAX)
    }

    pub fn with_remaining(file: File, hash: Context, remaining: u64) -> io::Result<Self> {
        if remaining <= INLINE_LIMIT {
            let capacity = (remaining.max(1) as usize).min(WRITE_BYTES);
            return Ok(Self {
                mode: Mode::Inline(InlineOutput {
                    output: Some(BufWriter::with_capacity(capacity, file)),
                    hash: Some(hash),
                    discard: false,
                }),
            });
        }
        let frame_bytes = (remaining.min(FRAME_BYTES as u64) as usize).max(WRITE_BYTES);
        let aborted = Arc::new(AtomicBool::new(false));
        let worker_aborted = aborted.clone();
        let (sender, receiver) = mpsc::sync_channel::<Frame>(1);
        let (recycle, recycled) = mpsc::sync_channel(3);
        for _ in 0..2 {
            recycle.send(Vec::with_capacity(frame_bytes)).unwrap();
        }
        let worker = thread::Builder::new()
            .name("ciemnia-write".into())
            .stack_size(256 * 1024)
            .spawn(move || {
                let mut output = BufWriter::with_capacity(WRITE_BYTES, file);
                let mut hash = hash;
                let result = (|| {
                    while let Ok(mut frame) = crate::resource_time!(WorkerReceive, receiver.recv())
                    {
                        if worker_aborted.load(Ordering::Acquire) {
                            return Err(closed());
                        }
                        let written = crate::resource_time!(
                            WorkerWrite,
                            output.write_all(&frame.bytes).and_then(|()| {
                                if frame.flushed.is_some() {
                                    output.flush()
                                } else {
                                    Ok(())
                                }
                            })
                        );
                        if written.is_ok() {
                            crate::resource_time!(WorkerHash, hash.update(&frame.bytes));
                        }
                        if let Some(acknowledgement) = frame.flushed {
                            let acknowledged = written
                                .as_ref()
                                .map(|_| ())
                                .map_err(|error| io::Error::new(error.kind(), error.to_string()));
                            let _ = acknowledgement.send(acknowledged);
                        }
                        written?;
                        frame.bytes.clear();
                        // Three buffers leave room to return every frame during shutdown.
                        let _ = crate::resource_time!(WorkerRecycle, recycle.send(frame.bytes));
                    }
                    if worker_aborted.load(Ordering::Acquire) {
                        return Err(closed());
                    }
                    crate::resource_time!(WorkerFlush, output.flush())?;
                    Ok(hash)
                })();
                // Failed or aborted writes must discard unwritten bytes before recovery.
                drop(output.into_parts());
                result
            })?;
        Ok(Self {
            mode: Mode::Threaded(ThreadedOutput {
                sender: Some(sender),
                worker: Some(worker),
                pending: Vec::with_capacity(frame_bytes),
                recycled,
                frame_bytes,
                aborted,
            }),
        })
    }

    pub fn write(&mut self, bytes: &[u8], flush: bool) -> io::Result<()> {
        match &mut self.mode {
            Mode::Inline(inline) => {
                let output = inline.output.as_mut().ok_or_else(closed)?;
                let written = output
                    .write_all(bytes)
                    .and_then(|()| if flush { output.flush() } else { Ok(()) });
                if let Err(error) = written {
                    inline.discard = true;
                    return Err(error);
                }
                if let Some(hash) = &mut inline.hash {
                    hash.update(bytes);
                }
                Ok(())
            }
            Mode::Threaded(threaded) => threaded.write(bytes, flush),
        }
    }

    pub fn finish(&mut self) -> io::Result<Context> {
        match &mut self.mode {
            Mode::Inline(inline) => {
                let hash = inline.hash.take().ok_or_else(closed)?;
                let mut output = inline.output.take().ok_or_else(closed)?;
                if inline.discard {
                    drop(output.into_parts());
                    return Err(closed());
                }
                let result = output.flush();
                drop(output.into_parts());
                result?;
                Ok(hash)
            }
            Mode::Threaded(threaded) => threaded.finish(),
        }
    }

    pub fn barrier(&mut self) -> io::Result<()> {
        match &mut self.mode {
            Mode::Inline(inline) => {
                let output = inline.output.as_mut().ok_or_else(closed)?;
                if let Err(error) = output.flush() {
                    inline.discard = true;
                    return Err(error);
                }
                Ok(())
            }
            Mode::Threaded(threaded) => threaded.send(true),
        }
    }

    pub fn abort(mut self) {
        match &mut self.mode {
            Mode::Inline(inline) => {
                inline.discard = true;
                inline.hash.take();
                if let Some(output) = inline.output.take() {
                    drop(output.into_parts());
                }
            }
            Mode::Threaded(threaded) => {
                threaded.aborted.store(true, Ordering::Release);
                threaded.pending.clear();
                threaded.sender.take();
                if let Some(worker) = threaded.worker.take() {
                    let _ = worker.join();
                }
            }
        }
    }

    pub fn failure(mut self, cause: io::Error) -> io::Error {
        match &mut self.mode {
            Mode::Inline(inline) => {
                inline.discard = true;
                inline.hash.take();
                if let Some(output) = inline.output.take() {
                    drop(output.into_parts());
                }
                cause
            }
            Mode::Threaded(threaded) => threaded.finish().err().unwrap_or(cause),
        }
    }
}

impl ThreadedOutput {
    fn send(&mut self, flush: bool) -> io::Result<()> {
        let (flushed, acknowledgement) = if flush {
            let (sender, receiver) = mpsc::sync_channel(1);
            (Some(sender), Some(receiver))
        } else {
            (None, None)
        };
        let bytes = std::mem::take(&mut self.pending);
        crate::resource_time!(
            QueueSend,
            self.sender
                .as_ref()
                .ok_or_else(closed)?
                .send(Frame { bytes, flushed })
                .map_err(|_| closed())
        )?;
        self.pending =
            crate::resource_time!(RecycleWait, self.recycled.recv()).map_err(|_| closed())?;
        if let Some(acknowledgement) = acknowledgement {
            crate::resource_time!(FlushWait, acknowledgement.recv()).map_err(|_| closed())??;
        }
        Ok(())
    }

    fn write(&mut self, mut bytes: &[u8], flush: bool) -> io::Result<()> {
        if flush {
            if !self.pending.is_empty() {
                self.send(true)?;
            }
            for frame in bytes.chunks(WRITE_BYTES) {
                crate::resource_time!(Copy, self.pending.extend_from_slice(frame));
                self.send(true)?;
            }
            return Ok(());
        }
        while !bytes.is_empty() {
            let count = (self.frame_bytes - self.pending.len()).min(bytes.len());
            crate::resource_time!(Copy, self.pending.extend_from_slice(&bytes[..count]));
            bytes = &bytes[count..];
            if self.pending.len() == self.frame_bytes {
                self.send(false)?;
            }
        }
        Ok(())
    }

    fn finish(&mut self) -> io::Result<Context> {
        if !self.pending.is_empty() {
            let _ = self.send(false);
        }
        self.sender.take();
        crate::resource_time!(
            Join,
            self.worker
                .take()
                .ok_or_else(closed)?
                .join()
                .map_err(|_| closed())
        )?
    }
}

impl Drop for ChunkOutput {
    fn drop(&mut self) {
        match &mut self.mode {
            Mode::Inline(inline) => {
                if let Some(mut output) = inline.output.take() {
                    if !inline.discard {
                        let _ = output.flush();
                    }
                    drop(output.into_parts());
                }
            }
            Mode::Threaded(threaded) => {
                if threaded.worker.is_some() {
                    let _ = threaded.finish();
                }
            }
        }
    }
}

fn closed() -> io::Error {
    io::Error::other("Upload writer stopped")
}

#[cfg(test)]
#[path = "../../../../tools/demo-media/fixtures/protocol_payload.rs"]
mod media;

#[cfg(test)]
mod tests {
    use super::*;

    fn path() -> std::path::PathBuf {
        std::env::temp_dir().join(format!(
            "ciemnia-writer-{}-{}.part",
            std::process::id(),
            std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .unwrap()
                .as_nanos()
        ))
    }

    fn threaded(output: &ChunkOutput) -> &ThreadedOutput {
        match &output.mode {
            Mode::Threaded(threaded) => threaded,
            Mode::Inline(_) => panic!("expected threaded output"),
        }
    }

    #[test]
    fn barriers_preserve_the_worker_buffers_and_hash_across_requests() {
        let path = path();
        let bytes = media::jpeg_payload(5 * FRAME_BYTES + 137);
        let mut output = ChunkOutput::new(
            File::create(&path).unwrap(),
            Context::new(&ring::digest::SHA256),
        )
        .unwrap();
        let worker = threaded(&output).worker.as_ref().unwrap().thread().id();
        let mut buffers = std::collections::HashSet::new();
        for (index, chunk) in bytes.chunks(FRAME_BYTES + 39).enumerate() {
            output.write(chunk, index == 0).unwrap();
            output.barrier().unwrap();
            assert_eq!(
                threaded(&output).worker.as_ref().unwrap().thread().id(),
                worker
            );
            assert_eq!(
                std::fs::read(&path).unwrap(),
                bytes[..((index + 1) * (FRAME_BYTES + 39)).min(bytes.len())]
            );
            buffers.insert(threaded(&output).pending.as_ptr() as usize);
            assert!(buffers.len() <= 3);
        }
        output.barrier().unwrap();
        assert_eq!(
            output.finish().unwrap().finish().as_ref(),
            ring::digest::digest(&ring::digest::SHA256, &bytes).as_ref()
        );
        std::fs::remove_file(path).unwrap();
    }

    #[test]
    fn three_buffers_preserve_fragmented_bytes_flush_and_final_hash() {
        let path = path();
        let bytes = media::jpeg_payload(8 * FRAME_BYTES + 211);
        let mut output = ChunkOutput::new(
            File::create(&path).unwrap(),
            Context::new(&ring::digest::SHA256),
        )
        .unwrap();
        let mut buffers =
            std::collections::HashSet::from([threaded(&output).pending.as_ptr() as usize]);
        output.write(&bytes[..64 * 1024], true).unwrap();
        assert_eq!(std::fs::read(&path).unwrap(), bytes[..64 * 1024]);
        buffers.insert(threaded(&output).pending.as_ptr() as usize);
        for fragment in bytes[64 * 1024..].chunks(15_937) {
            output.write(fragment, false).unwrap();
            assert_eq!(threaded(&output).pending.capacity(), FRAME_BYTES);
            assert!(threaded(&output).pending.len() < FRAME_BYTES);
            buffers.insert(threaded(&output).pending.as_ptr() as usize);
            assert!(buffers.len() <= 3);
        }
        let hash = output.finish().unwrap().finish();
        assert_eq!(
            hash.as_ref(),
            ring::digest::digest(&ring::digest::SHA256, &bytes).as_ref()
        );
        assert_eq!(std::fs::read(&path).unwrap(), bytes);
        buffers.insert(threaded(&output).pending.as_ptr() as usize);
        let returned: Vec<_> = threaded(&output).recycled.try_iter().collect();
        assert_eq!(returned.len(), 2);
        for buffer in returned {
            assert!(buffer.is_empty());
            assert_eq!(buffer.capacity(), FRAME_BYTES);
            buffers.insert(buffer.as_ptr() as usize);
        }
        assert_eq!(buffers.len(), 3);
        assert!(threaded(&output).worker.is_none());
        assert!(threaded(&output).sender.is_none());
        std::fs::remove_file(path).unwrap();
    }

    #[test]
    fn dropping_recycled_buffers_drains_the_queue_and_partial_frame() {
        let path = path();
        let bytes = media::jpeg_payload(7 * FRAME_BYTES + 177);
        {
            let mut output = ChunkOutput::new(
                File::create(&path).unwrap(),
                Context::new(&ring::digest::SHA256),
            )
            .unwrap();
            for fragment in bytes.chunks(31_337) {
                output.write(fragment, false).unwrap();
            }
        }
        assert_eq!(std::fs::read(&path).unwrap(), bytes);
        std::fs::remove_file(path).unwrap();
    }

    #[test]
    fn closed_queue_preserves_the_original_disk_error() {
        let path = path();
        File::create(&path).unwrap();
        let readonly = File::open(&path).unwrap();
        let expected = readonly
            .try_clone()
            .unwrap()
            .write(&media::jpeg_payload(64))
            .unwrap_err();
        let mut output = ChunkOutput::new(readonly, Context::new(&ring::digest::SHA256)).unwrap();
        let disconnected = output
            .write(&media::jpeg_payload(3 * FRAME_BYTES), false)
            .unwrap_err();
        let original = output.failure(disconnected);
        assert_eq!(original.kind(), expected.kind());
        assert_eq!(original.raw_os_error(), expected.raw_os_error());
        std::fs::remove_file(path).unwrap();
    }

    #[test]
    fn small_files_stay_inline_and_abort_discards_buffered_bytes() {
        let inline_path = path();
        let bytes = media::jpeg_payload(128 * 1024);
        let mut inline = ChunkOutput::with_remaining(
            File::create(&inline_path).unwrap(),
            Context::new(&ring::digest::SHA256),
            bytes.len() as u64,
        )
        .unwrap();
        assert!(matches!(inline.mode, Mode::Inline(_)));
        inline.write(&bytes[..32 * 1024], false).unwrap();
        inline.barrier().unwrap();
        inline.write(&bytes[32 * 1024..], false).unwrap();
        let digest = inline.finish().unwrap().finish();
        assert_eq!(
            digest.as_ref(),
            ring::digest::digest(&ring::digest::SHA256, &bytes).as_ref()
        );
        assert_eq!(std::fs::read(&inline_path).unwrap(), bytes);
        std::fs::remove_file(inline_path).unwrap();

        let abort_path = path();
        let mut aborted = ChunkOutput::with_remaining(
            File::create(&abort_path).unwrap(),
            Context::new(&ring::digest::SHA256),
            300 * 1024,
        )
        .unwrap();
        assert_eq!(threaded(&aborted).frame_bytes, 300 * 1024);
        aborted.write(&bytes[..64 * 1024], false).unwrap();
        aborted.abort();
        assert!(std::fs::read(&abort_path).unwrap().is_empty());
        std::fs::remove_file(abort_path).unwrap();
    }
}
