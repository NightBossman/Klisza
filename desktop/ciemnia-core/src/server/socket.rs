use socket2::SockRef;
use std::{io, net::TcpStream};

const BUFFER_BYTES: usize = 256 * 1024;

pub fn configure_client_tcp(stream: &TcpStream) -> io::Result<()> {
    configure_socket(SockRef::from(stream))
}

pub(super) fn configure_socket(socket: SockRef<'_>) -> io::Result<()> {
    socket.set_tcp_nodelay(true)?;
    socket.set_send_buffer_size(BUFFER_BYTES)?;
    socket.set_recv_buffer_size(BUFFER_BYTES)
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn stream_buffers_allow_pipelining_and_nodelay_is_enabled() {
        let listener = std::net::TcpListener::bind((std::net::Ipv4Addr::LOCALHOST, 0)).unwrap();
        let client = TcpStream::connect(listener.local_addr().unwrap()).unwrap();
        let (server, _) = listener.accept().unwrap();
        for stream in [&client, &server] {
            configure_client_tcp(stream).unwrap();
            let socket = SockRef::from(stream);
            assert!(socket.tcp_nodelay().unwrap());
            assert!(socket.send_buffer_size().unwrap() >= BUFFER_BYTES);
            assert!(socket.recv_buffer_size().unwrap() >= BUFFER_BYTES);
        }
    }
}
