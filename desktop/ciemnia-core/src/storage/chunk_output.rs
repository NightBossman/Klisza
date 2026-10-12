use ring::digest::Context;
use std::{
    fs::File,
    io::{self, BufWriter, Write},
    sync::mpsc::{self, Receiver, SyncSender},
    thread::{self, JoinHandle},
};

const FRAME_BYTES: usize = 1024 * 1024;
const WRITE_BYTES: usize = 64 * 1024;

struct Frame {
    bytes: Vec<u8>,
    flushed: Option<SyncSender<io::Result<()>>>,
}

pub(super) struct ChunkOutput {
    sender: Option<SyncSender<Frame>>,
    worker: Option<JoinHandle<io::Result<Context>>>,
    pending: Vec<u8>,
    recycled: Receiver<Vec<u8>>,
}

impl ChunkOutput {
    pub fn new(file: File, hash: Context) -> io::Result<Self> {
        let (sender, receiver) = mpsc::sync_channel::<Frame>(1);
        let (recycle, recycled) = mpsc::sync_channel(3);
        for _ in 0..2 {
            recycle.send(Vec::with_capacity(FRAME_BYTES)).unwrap();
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
                        let written = crate::resource_time!(
                            WorkerWrite,
                            write_frame(&mut output, &frame.bytes).and_then(|()| {
                                if frame.flushed.is_some() {
                                    output.flush()
                                } else {
                                    Ok(())
                                }
                            })
                        );
                        if let Some(acknowledgement) = frame.flushed {
                            let acknowledged = written
                                .as_ref()
                                .map(|_| ())
                                .map_err(|error| io::Error::new(error.kind(), error.to_string()));
                            let _ = acknowledgement.send(acknowledged);
                        }
                        written?;
                        crate::resource_time!(WorkerHash, hash.update(&frame.bytes));
                        frame.bytes.clear();
                        // Three buffers leave room to return every frame during shutdown.
                        let _ = crate::resource_time!(WorkerRecycle, recycle.send(frame.bytes));
                    }
                    crate::resource_time!(WorkerFlush, output.flush())?;
                    Ok(hash)
                })();
                // Failed writes must discard unwritten bytes before prefix recovery.
                drop(output.into_parts());
                result
            })?;
        Ok(Self {
            sender: Some(sender),
            worker: Some(worker),
            pending: Vec::with_capacity(FRAME_BYTES),
            recycled,
        })
    }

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

    pub fn write(&mut self, mut bytes: &[u8], flush: bool) -> io::Result<()> {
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
            let count = (FRAME_BYTES - self.pending.len()).min(bytes.len());
            crate::resource_time!(Copy, self.pending.extend_from_slice(&bytes[..count]));
            bytes = &bytes[count..];
            if self.pending.len() == FRAME_BYTES {
                self.send(false)?;
            }
        }
        Ok(())
    }

    pub fn finish(&mut self) -> io::Result<Context> {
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

    pub fn failure(mut self, cause: io::Error) -> io::Error {
        self.finish().err().unwrap_or(cause)
    }
}

impl Drop for ChunkOutput {
    fn drop(&mut self) {
        if self.worker.is_some() {
            let _ = self.finish();
        }
    }
}

fn closed() -> io::Error {
    io::Error::other("Upload writer stopped")
}

fn write_frame(output: &mut impl Write, bytes: &[u8]) -> io::Result<()> {
    for slice in bytes.chunks(WRITE_BYTES) {
        output.write_all(slice)?;
    }
    Ok(())
}

#[cfg(test)]
#[path = "../../../../tools/demo-media/fixtures/protocol_payload.rs"]
mod media;

#[cfg(test)]
mod tests {
    use super::*;

    #[derive(Default)]
    struct RecordingWriter {
        bytes: Vec<u8>,
        writes: Vec<usize>,
        fail_on: Option<usize>,
    }

    impl Write for RecordingWriter {
        fn write(&mut self, bytes: &[u8]) -> io::Result<usize> {
            self.writes.push(bytes.len());
            if self.fail_on == Some(self.writes.len()) {
                return Err(io::Error::from_raw_os_error(33));
            }
            self.bytes.extend_from_slice(bytes);
            Ok(bytes.len())
        }

        fn flush(&mut self) -> io::Result<()> {
            Ok(())
        }
    }

    #[test]
    fn write_calls_are_bounded_and_preserve_the_partial_tail() {
        let bytes = media::jpeg_payload(FRAME_BYTES + 211);
        let mut output = BufWriter::with_capacity(WRITE_BYTES, RecordingWriter::default());
        write_frame(&mut output, &bytes).unwrap();
        output.flush().unwrap();
        let writer = output.into_inner().map_err(|_| ()).unwrap();
        assert_eq!(writer.bytes, bytes);
        assert_eq!(writer.writes, [vec![WRITE_BYTES; 16], vec![211]].concat());
    }

    #[test]
    fn second_write_failure_preserves_the_written_prefix_and_original_cause() {
        let bytes = media::jpeg_payload(FRAME_BYTES);
        let mut output = BufWriter::with_capacity(
            WRITE_BYTES,
            RecordingWriter {
                fail_on: Some(2),
                ..RecordingWriter::default()
            },
        );
        let error = write_frame(&mut output, &bytes).unwrap_err();
        assert_eq!(error.raw_os_error(), Some(33));
        let (writer, unwritten) = output.into_parts();
        assert_eq!(writer.bytes, bytes[..WRITE_BYTES]);
        assert_eq!(writer.writes, vec![WRITE_BYTES; 2]);
        assert!(unwritten.unwrap().is_empty());
    }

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

    #[test]
    fn three_buffers_preserve_fragmented_bytes_flush_and_final_hash() {
        let path = path();
        let bytes = media::jpeg_payload(8 * FRAME_BYTES + 211);
        let mut output = ChunkOutput::new(
            File::create(&path).unwrap(),
            Context::new(&ring::digest::SHA256),
        )
        .unwrap();
        let mut buffers = std::collections::HashSet::from([output.pending.as_ptr() as usize]);
        output.write(&bytes[..64 * 1024], true).unwrap();
        assert_eq!(std::fs::read(&path).unwrap(), bytes[..64 * 1024]);
        buffers.insert(output.pending.as_ptr() as usize);
        for fragment in bytes[64 * 1024..].chunks(15_937) {
            output.write(fragment, false).unwrap();
            assert_eq!(output.pending.capacity(), FRAME_BYTES);
            assert!(output.pending.len() < FRAME_BYTES);
            buffers.insert(output.pending.as_ptr() as usize);
            assert!(buffers.len() <= 3);
        }
        let hash = output.finish().unwrap().finish();
        assert_eq!(
            hash.as_ref(),
            ring::digest::digest(&ring::digest::SHA256, &bytes).as_ref()
        );
        assert_eq!(std::fs::read(&path).unwrap(), bytes);
        buffers.insert(output.pending.as_ptr() as usize);
        let returned: Vec<_> = output.recycled.try_iter().collect();
        assert_eq!(returned.len(), 2);
        for buffer in returned {
            assert!(buffer.is_empty());
            assert_eq!(buffer.capacity(), FRAME_BYTES);
            buffers.insert(buffer.as_ptr() as usize);
        }
        assert_eq!(buffers.len(), 3);
        assert!(output.worker.is_none());
        assert!(output.sender.is_none());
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
}
