use std::{future::Future, io, net::Ipv4Addr, pin::Pin};

use mdns_sd::{DaemonEvent, IfKind, Receiver, ServiceDaemon, ServiceInfo, UnregisterStatus};

use crate::protocol::PROTOCOL_VERSION;

pub const SERVICE_TYPE: &str = "_ciemnia._tcp.local.";
pub type DiscoveryFuture<'a> = Pin<Box<dyn Future<Output = io::Result<()>> + 'a>>;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Advertisement {
    pub name: String,
    pub ciemnia_id: String,
    pub port: u16,
}

pub trait Discovery: Send {
    fn publish(&mut self, advertisement: &Advertisement) -> io::Result<()>;
    fn withdraw(&mut self) -> DiscoveryFuture<'_>;
    fn next_error(&self) -> DiscoveryFuture<'_>;
    fn needs_refresh(&self, _advertisement: &Advertisement) -> io::Result<bool> {
        Ok(true)
    }
}

pub struct NoDiscovery;

impl Discovery for NoDiscovery {
    fn publish(&mut self, _: &Advertisement) -> io::Result<()> {
        Ok(())
    }
    fn withdraw(&mut self) -> DiscoveryFuture<'_> {
        Box::pin(async { Ok(()) })
    }
    fn next_error(&self) -> DiscoveryFuture<'_> {
        Box::pin(std::future::pending())
    }
}

#[derive(Default)]
pub struct MdnsDiscovery {
    daemon: Option<ServiceDaemon>,
    monitor: Option<Receiver<DaemonEvent>>,
    fullname: Option<String>,
    published: Option<(Advertisement, Vec<Ipv4Addr>)>,
    #[cfg(test)]
    test_network: Option<(u16, Vec<Ipv4Addr>)>,
}

fn address_rank(address: Ipv4Addr) -> u8 {
    match address.octets() {
        [192, 168, ..] => 0,
        [10, ..] => 1,
        [172, 16..=31, ..] => 2,
        [169, 254, ..] => 3,
        _ => 4,
    }
}

pub fn private_addresses(addresses: impl IntoIterator<Item = Ipv4Addr>) -> Vec<Ipv4Addr> {
    let mut addresses: Vec<_> = addresses
        .into_iter()
        .filter(|address| address.is_private() || address.is_link_local())
        .collect();
    addresses.sort_unstable_by_key(|address| (address_rank(*address), *address));
    addresses.dedup();
    addresses
}

pub fn local_addresses() -> io::Result<Vec<Ipv4Addr>> {
    let mut candidates: Vec<(bool, Ipv4Addr)> = if_addrs::get_if_addrs()?
        .into_iter()
        .filter(|interface| interface.is_oper_up())
        .filter_map(|interface| match interface.ip() {
            std::net::IpAddr::V4(address) if address.is_private() || address.is_link_local() => {
                Some((interface.is_p2p(), address))
            }
            _ => None,
        })
        .collect();
    // Try non-tunnel LAN addresses ahead of VPN/P2P and link-local addresses during QR pairing.
    candidates.sort_unstable_by_key(|(p2p, address)| (*p2p, address_rank(*address), *address));
    let mut ordered = Vec::with_capacity(candidates.len());
    for (_, address) in candidates {
        if !ordered.contains(&address) {
            ordered.push(address);
        }
    }
    Ok(ordered)
}

impl MdnsDiscovery {
    fn service(advertisement: &Advertisement, addresses: &[Ipv4Addr]) -> io::Result<ServiceInfo> {
        let addresses: Vec<_> = addresses
            .iter()
            .copied()
            .map(std::net::IpAddr::V4)
            .collect();
        let properties = [
            ("v", PROTOCOL_VERSION.to_string()),
            ("id", advertisement.ciemnia_id.clone()),
        ];
        ServiceInfo::new(
            SERVICE_TYPE,
            &advertisement.name,
            &format!("ciemnia-{}.local.", advertisement.ciemnia_id),
            addresses.as_slice(),
            advertisement.port,
            properties.as_slice(),
        )
        .map_err(io::Error::other)
    }

    fn network(&self) -> io::Result<(u16, Vec<Ipv4Addr>)> {
        #[cfg(test)]
        if let Some(network) = &self.test_network {
            return Ok(network.clone());
        }
        Ok((5353, local_addresses()?))
    }
}

impl Discovery for MdnsDiscovery {
    fn publish(&mut self, advertisement: &Advertisement) -> io::Result<()> {
        let (port, addresses) = self.network()?;
        let service = Self::service(advertisement, &addresses)?;
        let mut created = false;
        if self.daemon.is_none() {
            let daemon = ServiceDaemon::new_with_port(port).map_err(io::Error::other)?;
            created = true;
            let setup = (|| {
                daemon.set_ip_check_interval(0).map_err(io::Error::other)?;
                daemon
                    .disable_interface(IfKind::All)
                    .map_err(io::Error::other)?;
                if !addresses.is_empty() {
                    let kinds: Vec<IfKind> = addresses
                        .iter()
                        .copied()
                        .map(|address| IfKind::from(std::net::IpAddr::V4(address)))
                        .collect();
                    daemon.enable_interface(kinds).map_err(io::Error::other)?;
                }
                daemon.monitor().map_err(io::Error::other)
            })();
            match setup {
                Ok(monitor) => {
                    self.daemon = Some(daemon);
                    self.monitor = Some(monitor);
                }
                Err(error) => {
                    let _ = daemon.shutdown();
                    return Err(error);
                }
            }
        }
        let fullname = service.get_fullname().to_owned();
        if let Err(error) = self
            .daemon
            .as_ref()
            .unwrap()
            .register(service)
            .map_err(io::Error::other)
        {
            if created {
                self.monitor = None;
                if let Some(daemon) = self.daemon.take() {
                    let _ = daemon.shutdown();
                }
            }
            return Err(error);
        }
        let mut sorted = addresses;
        sorted.sort_unstable();
        self.published = Some((advertisement.clone(), sorted));
        self.fullname = Some(fullname);
        Ok(())
    }

    fn withdraw(&mut self) -> DiscoveryFuture<'_> {
        Box::pin(async move {
            self.monitor = None;
            self.published = None;
            let mut result = Ok(());
            if let Some(daemon) = self.daemon.take() {
                if let Some(fullname) = self.fullname.take() {
                    result = match daemon.unregister(&fullname) {
                        Ok(receiver) => match receiver.recv_async().await {
                            Ok(UnregisterStatus::OK | UnregisterStatus::NotFound) => Ok(()),
                            _ => Err(io::Error::other("mDNS withdrawal failed")),
                        },
                        Err(error) => Err(io::Error::other(error)),
                    };
                }
                let shutdown = match daemon.shutdown() {
                    Ok(receiver) => receiver
                        .recv_async()
                        .await
                        .map(|_| ())
                        .map_err(io::Error::other),
                    Err(error) => Err(io::Error::other(error)),
                };
                result = result.and(shutdown);
            }
            result
        })
    }

    fn needs_refresh(&self, advertisement: &Advertisement) -> io::Result<bool> {
        let Some((current_ad, current_addresses)) = &self.published else {
            return Ok(true);
        };
        if self.daemon.is_none() || current_ad != advertisement {
            return Ok(true);
        }
        let (_, mut addresses) = self.network()?;
        addresses.sort_unstable();
        Ok(&addresses != current_addresses)
    }

    fn next_error(&self) -> DiscoveryFuture<'_> {
        Box::pin(async move {
            let Some(receiver) = &self.monitor else {
                return std::future::pending().await;
            };
            loop {
                match receiver.recv_async().await {
                    Ok(DaemonEvent::Error(error)) => return Err(io::Error::other(error)),
                    Ok(_) => {}
                    Err(error) => return Err(io::Error::other(error)),
                }
            }
        })
    }
}

impl Drop for MdnsDiscovery {
    fn drop(&mut self) {
        if let Some(daemon) = self.daemon.take() {
            if let Some(fullname) = self.fullname.take() {
                let _ = daemon.unregister(&fullname);
            }
            let _ = daemon.shutdown();
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use mdns_sd::ServiceEvent;
    use std::{net::UdpSocket, time::Duration};

    fn advertisement() -> Advertisement {
        Advertisement {
            name: "Test Ciemnia".into(),
            ciemnia_id: "0123456789abcdef".into(),
            port: 50851,
        }
    }

    #[test]
    fn records_match_protocol_and_include_all_private_ipv4_addresses() {
        let addresses = private_addresses([
            Ipv4Addr::new(10, 0, 0, 2),
            Ipv4Addr::new(172, 16, 0, 2),
            Ipv4Addr::new(172, 31, 255, 2),
            Ipv4Addr::new(192, 168, 0, 2),
            Ipv4Addr::new(169, 254, 0, 2),
            Ipv4Addr::new(10, 0, 0, 2),
            Ipv4Addr::LOCALHOST,
            Ipv4Addr::UNSPECIFIED,
            Ipv4Addr::BROADCAST,
            Ipv4Addr::new(172, 15, 0, 2),
            Ipv4Addr::new(172, 32, 0, 2),
            Ipv4Addr::new(203, 0, 113, 2),
        ]);
        assert_eq!(addresses.len(), 5);
        assert_eq!(
            addresses,
            vec![
                Ipv4Addr::new(192, 168, 0, 2),
                Ipv4Addr::new(10, 0, 0, 2),
                Ipv4Addr::new(172, 16, 0, 2),
                Ipv4Addr::new(172, 31, 255, 2),
                Ipv4Addr::new(169, 254, 0, 2),
            ]
        );
        let service = MdnsDiscovery::service(&advertisement(), &addresses).unwrap();
        assert_eq!(service.get_type(), SERVICE_TYPE);
        assert_eq!(service.get_fullname(), "Test Ciemnia._ciemnia._tcp.local.");
        assert_eq!(service.get_port(), 50851);
        assert_eq!(service.get_property_val_str("v"), Some("1"));
        assert_eq!(service.get_property_val_str("id"), Some("0123456789abcdef"));
        assert_eq!(service.get_properties().len(), 2);
        assert_eq!(service.get_addresses_v4().len(), 5);
        assert!(service.get_host_ttl() >= 120);
    }

    #[test]
    fn multicast_resolves_records_and_goodbye_removes_service_before_ttl_expires() {
        let socket = UdpSocket::bind((Ipv4Addr::LOCALHOST, 0)).unwrap();
        let port = socket.local_addr().unwrap().port();
        drop(socket);
        let browser = ServiceDaemon::new_with_port(port).unwrap();
        browser.set_ip_check_interval(0).unwrap();
        browser.disable_interface(IfKind::All).unwrap();
        browser.enable_interface(IfKind::LoopbackV4).unwrap();
        let events = browser.browse(SERVICE_TYPE).unwrap();
        let mut publisher = MdnsDiscovery::default();
        publisher.test_network = Some((port, vec![Ipv4Addr::LOCALHOST]));
        publisher.publish(&advertisement()).unwrap();
        assert!(!publisher.needs_refresh(&advertisement()).unwrap());
        publisher.test_network = Some((port, vec![Ipv4Addr::new(192, 168, 1, 9)]));
        assert!(publisher.needs_refresh(&advertisement()).unwrap());
        publisher.test_network = Some((port, vec![Ipv4Addr::LOCALHOST]));
        assert_eq!(
            publisher
                .daemon
                .as_ref()
                .unwrap()
                .get_ip_check_interval()
                .unwrap(),
            0
        );
        let deadline = std::time::Instant::now() + Duration::from_secs(8);
        loop {
            let event = events
                .recv_deadline(deadline)
                .expect("multicast service resolution");
            if let ServiceEvent::ServiceResolved(service) = event {
                assert_eq!(service.get_fullname(), "Test Ciemnia._ciemnia._tcp.local.");
                assert_eq!(service.get_port(), 50851);
                assert_eq!(service.get_property_val_str("v"), Some("1"));
                assert_eq!(service.get_property_val_str("id"), Some("0123456789abcdef"));
                assert_eq!(service.get_addresses_v4(), [Ipv4Addr::LOCALHOST].into());
                break;
            }
        }
        let runtime = tokio::runtime::Builder::new_current_thread()
            .enable_all()
            .build()
            .unwrap();
        runtime.block_on(publisher.withdraw()).unwrap();
        assert!(publisher.daemon.is_none());
        let deadline = std::time::Instant::now() + Duration::from_secs(4);
        loop {
            if let ServiceEvent::ServiceRemoved(_, fullname) =
                events.recv_deadline(deadline).expect("TTL-zero goodbye")
            {
                assert_eq!(fullname, "Test Ciemnia._ciemnia._tcp.local.");
                break;
            }
        }
        browser.stop_browse(SERVICE_TYPE).unwrap();
        browser
            .shutdown()
            .unwrap()
            .recv_timeout(Duration::from_secs(2))
            .unwrap();
    }

    #[test]
    fn multicast_republication_uses_new_network_snapshot_after_disconnect() {
        let sockets = [
            UdpSocket::bind((Ipv4Addr::LOCALHOST, 0)).unwrap(),
            UdpSocket::bind((Ipv4Addr::LOCALHOST, 0)).unwrap(),
        ];
        let ports = sockets.map(|socket| socket.local_addr().unwrap().port());
        let browsers = ports.map(|port| {
            let daemon = ServiceDaemon::new_with_port(port).unwrap();
            daemon.set_ip_check_interval(0).unwrap();
            daemon.disable_interface(IfKind::All).unwrap();
            daemon.enable_interface(IfKind::LoopbackV4).unwrap();
            daemon
        });
        let events = browsers
            .each_ref()
            .map(|browser| browser.browse(SERVICE_TYPE).unwrap());
        let runtime = tokio::runtime::Builder::new_current_thread()
            .enable_all()
            .build()
            .unwrap();
        let mut publisher = MdnsDiscovery::default();
        let mut service = advertisement();
        for (index, port) in ports.into_iter().enumerate() {
            publisher.test_network = Some((port, vec![]));
            publisher.publish(&service).unwrap();
            runtime.block_on(publisher.withdraw()).unwrap();
            publisher.test_network = Some((port, vec![Ipv4Addr::LOCALHOST]));
            service.port += 1;
            publisher.publish(&service).unwrap();
            assert_eq!(
                publisher
                    .daemon
                    .as_ref()
                    .unwrap()
                    .get_ip_check_interval()
                    .unwrap(),
                0
            );
            let deadline = std::time::Instant::now() + Duration::from_secs(8);
            loop {
                if let ServiceEvent::ServiceResolved(resolved) =
                    events[index].recv_deadline(deadline).unwrap()
                {
                    assert_eq!(resolved.get_port(), service.port);
                    assert_eq!(resolved.get_addresses_v4(), [Ipv4Addr::LOCALHOST].into());
                    assert_eq!(
                        resolved.get_property_val_str("id"),
                        Some(service.ciemnia_id.as_str())
                    );
                    break;
                }
            }
            runtime.block_on(publisher.withdraw()).unwrap();
            assert!(publisher.daemon.is_none());
            let deadline = std::time::Instant::now() + Duration::from_secs(4);
            loop {
                if let ServiceEvent::ServiceRemoved(_, _) =
                    events[index].recv_deadline(deadline).unwrap()
                {
                    break;
                }
            }
        }
        for browser in browsers {
            browser.stop_browse(SERVICE_TYPE).unwrap();
            browser
                .shutdown()
                .unwrap()
                .recv_timeout(Duration::from_secs(2))
                .unwrap();
        }
    }
}
