use socket2::{SockRef, TcpKeepalive};
use std::{io, net::TcpStream, time::Duration};

const SEND_BUFFER_BYTES: usize = 1024 * 1024;
const RECV_BUFFER_BYTES: usize = 2 * 1024 * 1024;
const KEEPALIVE_IDLE: Duration = Duration::from_secs(10);
const KEEPALIVE_INTERVAL: Duration = Duration::from_secs(1);

pub fn configure_client_tcp(stream: &TcpStream) -> io::Result<()> {
    configure_socket(SockRef::from(stream))
}

pub(super) fn configure_socket(socket: SockRef<'_>) -> io::Result<()> {
    socket.set_tcp_nodelay(true)?;
    // Buffer sizes and keepalive are best-effort so OS caps or unusual providers do not kill sockets.
    let _ = socket.set_send_buffer_size(SEND_BUFFER_BYTES);
    let _ = socket.set_recv_buffer_size(RECV_BUFFER_BYTES);
    let keepalive = TcpKeepalive::new()
        .with_time(KEEPALIVE_IDLE)
        .with_interval(KEEPALIVE_INTERVAL);
    let _ = socket.set_tcp_keepalive(&keepalive);
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    const MIN_BUFFER_BYTES: usize = 256 * 1024;

    #[test]
    fn stream_buffers_allow_pipelining_and_nodelay_is_enabled() {
        let listener = std::net::TcpListener::bind((std::net::Ipv4Addr::LOCALHOST, 0)).unwrap();
        let client = TcpStream::connect(listener.local_addr().unwrap()).unwrap();
        let (server, _) = listener.accept().unwrap();
        for stream in [&client, &server] {
            configure_client_tcp(stream).unwrap();
            let socket = SockRef::from(stream);
            assert!(socket.tcp_nodelay().unwrap());
            assert!(socket.send_buffer_size().unwrap() >= MIN_BUFFER_BYTES);
            assert!(socket.recv_buffer_size().unwrap() >= MIN_BUFFER_BYTES);
            assert!(socket.keepalive().unwrap());
        }
    }
}
