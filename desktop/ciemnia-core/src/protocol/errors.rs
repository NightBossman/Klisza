use serde::{Deserialize, Serialize};
use serde_json::{Map, Value};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ErrorClass {
    Transient,
    Wait,
    Permanent,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ErrorDetector {
    Klisza,
    Ciemnia,
    Both,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct ErrorInfo {
    pub code: ErrorCode,
    pub title: &'static str,
    pub class: ErrorClass,
    pub detector: ErrorDetector,
    pub advice: &'static str,
    pub http_status: Option<u16>,
    pub transient_attempts: Option<u32>,
}

macro_rules! error_catalog {
    ($(($variant:ident, $wire:literal, $title:literal, $class:ident, $detector:ident,
        $advice:literal, $http:expr, $attempts:expr)),+ $(,)?) => {
        #[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
        pub enum ErrorCode {
            $(#[serde(rename = $wire)] $variant),+
        }

        pub const ERROR_CATALOG: &[ErrorInfo] = &[
            $(ErrorInfo {
                code: ErrorCode::$variant,
                title: $title,
                class: ErrorClass::$class,
                detector: ErrorDetector::$detector,
                advice: $advice,
                http_status: $http,
                transient_attempts: $attempts,
            }),+
        ];

        impl ErrorCode {
            pub const fn as_str(self) -> &'static str {
                match self { $(Self::$variant => $wire),+ }
            }

            pub fn info(self) -> &'static ErrorInfo {
                ERROR_CATALOG.iter().find(|entry| entry.code == self)
                    .expect("every error code has a catalog entry")
            }
        }
    };
}

error_catalog! {
    (N1, "E-N1", "Brak Wi-Fi", Wait, Klisza,
        "Połącz się z siecią domową", None, None),
    (N2, "E-N2", "VPN blokuje sieć lokalną", Wait, Klisza,
        "Wyłącz VPN albo zezwól w nim na ruch lokalny", None, None),
    (N3, "E-N3", "Nie znaleziono Ciemni", Wait, Klisza,
        "Sprawdź komputer i ikonę Ciemni w zasobniku", None, None),
    (N4, "E-N4", "Komputer nieosiągalny", Transient, Klisza,
        "Zezwól Ciemni w zaporze dla sieci prywatnych", None, None),
    (N5, "E-N5", "Połączenie zerwane", Transient, Klisza,
        "Wysyłka wznowi się sama od miejsca przerwania", None, None),
    (S1, "E-S1", "Certyfikat się nie zgadza", Permanent, Klisza,
        "Sparuj ponownie, jeśli Ciemnia była reinstalowana", None, None),
    (S2, "E-S2", "Urządzenie niesparowane", Permanent, Ciemnia,
        "Sparuj ponownie", Some(401), None),
    (S3, "E-S3", "Niezgodna wersja protokołu", Permanent, Both,
        "Zaktualizuj obie z tego samego wydania", Some(426), None),
    (S4, "E-S4", "Kod parowania wygasł", Permanent, Ciemnia,
        "Rozpocznij parowanie od nowa", Some(401), None),
    (C1, "E-C1", "Odbieranie wstrzymane", Wait, Ciemnia,
        "Włącz odbieranie w zasobniku", Some(503), None),
    (C2, "E-C2", "Brak miejsca na dysku", Permanent, Ciemnia,
        "Zwolnij miejsce albo zmień folder zapisu", Some(507), None),
    (C3, "E-C3", "Folder zapisu niedostępny", Permanent, Ciemnia,
        "Podłącz dysk albo wybierz folder w zasobniku", Some(503), None),
    (C4, "E-C4", "Brak uprawnień do zapisu", Permanent, Ciemnia,
        "Wybierz inny folder zapisu", Some(403), None),
    (C5, "E-C5", "Konflikt nazwy folderu", Permanent, Ciemnia,
        "Zmień nazwę albumu albo folderu na PC", Some(409), None),
    (C6, "E-C6", "Błąd zapisu na dysku", Transient, Ciemnia,
        "Sprawdź dysk docelowy", Some(500), Some(3)),
    (F1, "E-F1", "Plik zmienił się lub zniknął", Permanent, Klisza,
        "Wyślij aktualną wersję albo usuń z kolejki", None, None),
    (F2, "E-F2", "Niezgodny skrót", Transient, Ciemnia,
        "Zwykle znika przy ponownej próbie", Some(422), Some(3)),
    (F3, "E-F3", "Typ odrzucony", Permanent, Ciemnia,
        "Ten plik nie zostanie przyjęty", Some(415), None),
    (F4, "E-F4", "Plik przekracza limit", Permanent, Ciemnia,
        "Zwiększ limit w Ciemni", Some(413), None),
    (A1, "E-A1", "System wstrzymał zadanie", Transient, Klisza,
        "Ustaw baterię Kliszy na „Bez ograniczeń”", None, None),
    (A2, "E-A2", "Brak dostępu do pliku", Permanent, Klisza,
        "Przywróć uprawnienia w ustawieniach", None, None),
    (A3, "E-A3", "Brak zgody na sieć lokalną", Permanent, Klisza,
        "Zezwól Kliszy na dostęp do urządzeń w pobliżu", None, None),
    (X1, "E-X1", "Nieoczekiwany błąd", Transient, Both,
        "Skopiuj dziennik i dołącz go do następnego planu", Some(500), Some(3)),
}

impl ErrorCode {
    pub fn class_after_attempts(self, failed_attempts: u32) -> ErrorClass {
        let info = self.info();
        if info
            .transient_attempts
            .is_some_and(|limit| failed_attempts >= limit)
        {
            ErrorClass::Permanent
        } else {
            info.class
        }
    }
}

impl std::fmt::Display for ErrorCode {
    fn fmt(&self, formatter: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        formatter.write_str(self.as_str())
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ErrorResponse {
    pub error: ProtocolError,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ProtocolError {
    pub code: ErrorCode,
    pub message: String,
    pub class: ErrorClass,
    pub details: Map<String, Value>,
}

impl ErrorResponse {
    pub fn new(code: ErrorCode, details: Map<String, Value>) -> Self {
        let info = code.info();
        Self {
            error: ProtocolError {
                code,
                message: info.title.into(),
                class: info.class,
                details,
            },
        }
    }
}
