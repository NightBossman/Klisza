use std::{
    future::Future,
    io,
    pin::Pin,
    task::{Context, Poll, ready},
    time::Duration,
};

use tokio::{
    io::{AsyncRead, AsyncWrite, ReadBuf},
    time::Sleep,
};

const READ_BUFFER_BYTES: usize = 64 * 1024;

pub(super) struct BufferedRead<T> {
    inner: T,
    buffer: Vec<u8>,
    pos: usize,
    filled: usize,
}

impl<T> BufferedRead<T> {
    pub fn new(inner: T) -> Self {
        Self {
            inner,
            buffer: Vec::new(),
            pos: 0,
            filled: 0,
        }
    }
}

impl<T: AsyncRead + Unpin> AsyncRead for BufferedRead<T> {
    fn poll_read(
        self: Pin<&mut Self>,
        cx: &mut Context<'_>,
        output: &mut ReadBuf<'_>,
    ) -> Poll<io::Result<()>> {
        let this = self.get_mut();
        if this.pos == this.filled {
            if output.remaining() >= READ_BUFFER_BYTES {
                return Pin::new(&mut this.inner).poll_read(cx, output);
            }
            if this.buffer.is_empty() {
                // Allocate lazily so idle or immediately dropped sockets hold no heap buffer.
                this.buffer = vec![0; READ_BUFFER_BYTES];
            }
            let mut scratch = ReadBuf::new(&mut this.buffer);
            ready!(Pin::new(&mut this.inner).poll_read(cx, &mut scratch))?;
            this.pos = 0;
            this.filled = scratch.filled().len();
            if this.filled == 0 {
                return Poll::Ready(Ok(()));
            }
        }
        let available = &this.buffer[this.pos..this.filled];
        let count = available.len().min(output.remaining());
        output.put_slice(&available[..count]);
        this.pos += count;
        Poll::Ready(Ok(()))
    }
}

impl<T: AsyncWrite + Unpin> AsyncWrite for BufferedRead<T> {
    fn poll_write(
        self: Pin<&mut Self>,
        cx: &mut Context<'_>,
        bytes: &[u8],
    ) -> Poll<io::Result<usize>> {
        Pin::new(&mut self.get_mut().inner).poll_write(cx, bytes)
    }

    fn poll_flush(self: Pin<&mut Self>, cx: &mut Context<'_>) -> Poll<io::Result<()>> {
        Pin::new(&mut self.get_mut().inner).poll_flush(cx)
    }

    fn poll_shutdown(self: Pin<&mut Self>, cx: &mut Context<'_>) -> Poll<io::Result<()>> {
        Pin::new(&mut self.get_mut().inner).poll_shutdown(cx)
    }
}

pub(super) struct TimeoutWrite<T> {
    inner: T,
    timeout: Duration,
    deadline: Option<Pin<Box<Sleep>>>,
}

impl<T> TimeoutWrite<T> {
    pub fn new(inner: T, timeout: Duration) -> Self {
        Self {
            inner,
            timeout,
            deadline: None,
        }
    }

    fn poll_deadline<R>(
        &mut self,
        cx: &mut Context<'_>,
        result: Poll<io::Result<R>>,
    ) -> Poll<io::Result<R>> {
        match result {
            Poll::Ready(value) => {
                self.deadline = None;
                Poll::Ready(value)
            }
            Poll::Pending => {
                let deadline = self
                    .deadline
                    .get_or_insert_with(|| Box::pin(tokio::time::sleep(self.timeout)));
                if deadline.as_mut().poll(cx).is_ready() {
                    self.deadline = None;
                    Poll::Ready(Err(io::Error::new(
                        io::ErrorKind::TimedOut,
                        "Socket write timed out",
                    )))
                } else {
                    Poll::Pending
                }
            }
        }
    }
}

impl<T: AsyncRead + Unpin> AsyncRead for TimeoutWrite<T> {
    fn poll_read(
        self: Pin<&mut Self>,
        cx: &mut Context<'_>,
        output: &mut ReadBuf<'_>,
    ) -> Poll<io::Result<()>> {
        Pin::new(&mut self.get_mut().inner).poll_read(cx, output)
    }
}

impl<T: AsyncWrite + Unpin> AsyncWrite for TimeoutWrite<T> {
    fn poll_write(
        self: Pin<&mut Self>,
        cx: &mut Context<'_>,
        bytes: &[u8],
    ) -> Poll<io::Result<usize>> {
        let this = self.get_mut();
        let result = Pin::new(&mut this.inner).poll_write(cx, bytes);
        this.poll_deadline(cx, result)
    }

    fn poll_flush(self: Pin<&mut Self>, cx: &mut Context<'_>) -> Poll<io::Result<()>> {
        let this = self.get_mut();
        let result = Pin::new(&mut this.inner).poll_flush(cx);
        this.poll_deadline(cx, result)
    }

    fn poll_shutdown(self: Pin<&mut Self>, cx: &mut Context<'_>) -> Poll<io::Result<()>> {
        let this = self.get_mut();
        let result = Pin::new(&mut this.inner).poll_shutdown(cx);
        this.poll_deadline(cx, result)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::future::poll_fn;

    struct CountingReader {
        data: Vec<u8>,
        pos: usize,
        calls: usize,
    }

    impl AsyncRead for CountingReader {
        fn poll_read(
            self: Pin<&mut Self>,
            _: &mut Context<'_>,
            output: &mut ReadBuf<'_>,
        ) -> Poll<io::Result<()>> {
            let this = self.get_mut();
            this.calls += 1;
            let count = (this.data.len() - this.pos).min(output.remaining());
            output.put_slice(&this.data[this.pos..this.pos + count]);
            this.pos += count;
            Poll::Ready(Ok(()))
        }
    }

    struct PendingWriter;

    impl AsyncWrite for PendingWriter {
        fn poll_write(
            self: Pin<&mut Self>,
            _: &mut Context<'_>,
            _: &[u8],
        ) -> Poll<io::Result<usize>> {
            Poll::Pending
        }
        fn poll_flush(self: Pin<&mut Self>, _: &mut Context<'_>) -> Poll<io::Result<()>> {
            Poll::Pending
        }
        fn poll_shutdown(self: Pin<&mut Self>, _: &mut Context<'_>) -> Poll<io::Result<()>> {
            Poll::Pending
        }
    }

    #[test]
    fn buffered_read_coalesces_small_reads_and_timeout_write_bounds_stalls() {
        let runtime = tokio::runtime::Builder::new_current_thread()
            .enable_time()
            .build()
            .unwrap();
        runtime.block_on(async {
            let source: Vec<u8> = (0..128 * 1024).map(|i| (i % 251) as u8).collect();
            let mut reader = BufferedRead::new(CountingReader {
                data: source.clone(),
                pos: 0,
                calls: 0,
            });
            let mut out = Vec::new();
            let mut chunk = [0u8; 4096];
            while out.len() < source.len() {
                let mut read_buf = ReadBuf::new(&mut chunk);
                poll_fn(|cx| Pin::new(&mut reader).poll_read(cx, &mut read_buf))
                    .await
                    .unwrap();
                assert!(!read_buf.filled().is_empty());
                out.extend_from_slice(read_buf.filled());
            }
            assert_eq!(out, source);
            assert_eq!(reader.inner.calls, 2);

            let mut writer = TimeoutWrite::new(PendingWriter, Duration::from_millis(25));
            let error = poll_fn(|cx| Pin::new(&mut writer).poll_write(cx, b"hello"))
                .await
                .unwrap_err();
            assert_eq!(error.kind(), io::ErrorKind::TimedOut);
            let error = poll_fn(|cx| Pin::new(&mut writer).poll_shutdown(cx))
                .await
                .unwrap_err();
            assert_eq!(error.kind(), io::ErrorKind::TimedOut);
        });
    }
}
