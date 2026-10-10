#[test]
fn native_computer_name_configures_ipv4_default_port_and_two_uploads() {
    let config = ciemnia::discovery::server_config().unwrap();
    assert!(!config.name.is_empty());
    assert!(config.name.encode_utf16().count() <= 15);
    assert_eq!(config.bind_address, std::net::Ipv4Addr::UNSPECIFIED);
    assert_eq!(config.preferred_port, 50850);
    assert_eq!(ciemnia_core::server::MAX_PARALLEL_UPLOADS, 2);
}
