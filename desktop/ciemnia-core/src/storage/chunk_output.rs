use ring::digest::Context;
use std::{
    fs::File,
    io::{self, BufWriter, Write},
    sync::mpsc::{self, SyncSender},
    thread::{self, JoinHandle},
};

const FRAME_BYTES: usize = 1024 * 1024;

struct Frame {
    bytes: Vec<u8>,
    flushed: Option<SyncSender<io::Result<()>>>,
}

pub(super) struct ChunkOutput {
    sender: Option<SyncSender<Frame>>,
    worker: Option<JoinHandle<io::Result<Context>>>,
    pending: Vec<u8>,
}

impl ChunkOutput {
    pub fn new(file: File, hash: Context) -> io::Result<Self> {
        let (sender, receiver) = mpsc::sync_channel::<Frame>(1);
        let worker = thread::Builder::new()
            .name("ciemnia-write".into())
            .stack_size(256 * 1024)
            .spawn(move || {
                let mut output = BufWriter::with_capacity(64 * 1024, file);
                let mut hash = hash;
                let result = (|| {
                    for frame in receiver {
                        let written = output.write_all(&frame.bytes).and_then(|()| {
                            if frame.flushed.is_some() {
                                output.flush()
                            } else {
                                Ok(())
                            }
                        });
                        if let Some(acknowledgement) = frame.flushed {
                            let acknowledged = written
                                .as_ref()
                                .map(|_| ())
                                .map_err(|error| io::Error::new(error.kind(), error.to_string()));
                            let _ = acknowledgement.send(acknowledged);
                        }
                        written?;
                        hash.update(&frame.bytes);
                    }
                    output.flush()?;
                    Ok(hash)
                })();
                // Failed writes must discard unwritten bytes before prefix recovery.
                drop(output.into_parts());
                result
            })?;
        Ok(Self {
            sender: Some(sender),
            worker: Some(worker),
            pending: Vec::new(),
        })
    }

    fn send(&self, bytes: Vec<u8>, flush: bool) -> io::Result<()> {
        let (flushed, acknowledgement) = if flush {
            let (sender, receiver) = mpsc::sync_channel(1);
            (Some(sender), Some(receiver))
        } else {
            (None, None)
        };
        self.sender
            .as_ref()
            .ok_or_else(closed)?
            .send(Frame { bytes, flushed })
            .map_err(|_| closed())?;
        if let Some(acknowledgement) = acknowledgement {
            acknowledgement.recv().map_err(|_| closed())??;
        }
        Ok(())
    }

    pub fn write(&mut self, mut bytes: &[u8], flush: bool) -> io::Result<()> {
        if flush {
            for frame in bytes.chunks(64 * 1024) {
                self.send(frame.to_vec(), true)?;
            }
            return Ok(());
        }
        while !bytes.is_empty() {
            if self.pending.is_empty() {
                self.pending.reserve_exact(FRAME_BYTES);
            }
            let count = (FRAME_BYTES - self.pending.len()).min(bytes.len());
            self.pending.extend_from_slice(&bytes[..count]);
            bytes = &bytes[count..];
            if self.pending.len() == FRAME_BYTES {
                let pending = std::mem::take(&mut self.pending);
                self.send(pending, false)?;
            }
        }
        Ok(())
    }

    pub fn finish(&mut self) -> io::Result<Context> {
        if !self.pending.is_empty() {
            let pending = std::mem::take(&mut self.pending);
            let _ = self.send(pending, false);
        }
        self.sender.take();
        self.worker
            .take()
            .ok_or_else(closed)?
            .join()
            .map_err(|_| closed())?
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
