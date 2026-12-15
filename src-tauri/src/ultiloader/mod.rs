//! UltiLoader: run Fabric, Quilt, Forge and NeoForge mods together in one
//! Minecraft 1.21.1 instance (https://github.com/soulvoid0/UltiLoader).
//!
//! An UltiLoader instance is an ordinary NeoForge 1.21.1 instance with a
//! `ultiloader.json` profile file in its directory. Three things make it one:
//!
//! - **Components** (installed into `mods/` and repaired before every launch):
//!   Sinytra Connector and Forgified Fabric API, which load Fabric and Quilt
//!   jars on NeoForge, and UltiLoader ForgeCompat, the runtime shims converted
//!   Forge mods call. Every download is pinned to a version and a digest.
//! - **Conversion**: before launch, every Forge jar in `mods/` is run through the
//!   UltiLoader converter (`java -jar`, on Lucerna's own Java 21 runtime). The
//!   converted jar takes the original's name; the original moves to
//!   `mods/.ultiloader/originals/`. A jar is written to a temp file and renamed
//!   into place, never rewritten in place, because instance mod jars are
//!   hardlinks into the shared mod cache.
//! - **Reports**: each conversion's JSON report is kept in
//!   `mods/.ultiloader/reports/`, and [`status`] returns them to the UI.
//!
//! Cross-version mods are out of scope, by design: a mod must be built for
//! 1.21.1. The converter says so in its verdict rather than guessing.

use crate::error::{Error, Result};
use crate::instances::schema::{InstanceFile, LoaderKind};
use crate::network::download::Checksum;
use serde::{Deserialize, Serialize};
use specta::Type;
use std::io::Read;
use std::path::{Path, PathBuf};

pub const PROFILE_FILE: &str = "ultiloader.json";
pub const MINECRAFT: &str = "1.21.1";
pub const CORE_VERSION: &str = "0.1.0";
const CORE_RELEASE: &str = "https://github.com/soulvoid0/UltiLoader/releases/download/core-v0.1.0/";
/// The Mojang runtime component that serves Java 21 (Minecraft 1.21.x).
const JRE_COMPONENT: &str = "java-runtime-delta";
const WORK_DIR: &str = ".ultiloader";

struct Pinned {
    file: &'static str,
    url: &'static str,
    checksum: fn() -> Checksum,
}

/// The converter tool, kept under the data root, not in any instance.
const CONVERTER: Pinned = Pinned {
    file: "ultiloader-converter-0.1.0.jar",
    url: "ultiloader-converter-0.1.0.jar",
    checksum: || Checksum::Sha256(CONVERTER_SHA256.into()),
};
const CONVERTER_SHA256: &str = "d467f2c46280593b1985968a6fe58674b1bf4ef35c33428fe49c2eb77925df65";
const FORGECOMPAT_SHA256: &str = "549133333c10e323900e781090640c3a5915be6c7e6890234fb3aa4ed555a7c0";

/// Mods every UltiLoader instance carries. Modrinth versions are immutable, so
/// pinning the version id and its sha1 pins the bytes.
const COMPONENTS: [Pinned; 3] = [
    Pinned {
        file: "connector-2.0.0-beta.17+1.21.1-full.jar",
        url: "https://cdn.modrinth.com/data/u58R1TMW/versions/IITF0PRC/connector-2.0.0-beta.17%2B1.21.1-full.jar",
        checksum: || Checksum::Sha1("15e652d3628b1bcb644b93576fcab154496f770a".into()),
    },
    Pinned {
        file: "forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar",
        url: "https://cdn.modrinth.com/data/Aqlf1Shp/versions/C4eskNuR/forgified-fabric-api-0.116.15%2B2.3.6%2B1.21.1.jar",
        checksum: || Checksum::Sha1("1fe1ca9f440cd30c86186e42505694b70ececc11".into()),
    },
    Pinned {
        file: "ultiloader-forgecompat-0.1.0.jar",
        url: "ultiloader-forgecompat-0.1.0.jar",
        checksum: || Checksum::Sha256(FORGECOMPAT_SHA256.into()),
    },
];

fn full_url(p: &Pinned) -> String {
    if p.url.starts_with("https://") {
        p.url.to_string()
    } else {
        format!("{CORE_RELEASE}{}", p.url)
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
struct Profile {
    schema: u32,
    core_version: String,
    minecraft: String,
}

/// One jar's state in an UltiLoader instance, for the UI.
#[derive(Debug, Clone, Serialize, Deserialize, Type, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct UltiJar {
    pub file_name: String,
    /// `neoforge`, `fabric`, `quilt`, `forge`, `legacy_forge` or `unknown`.
    pub loader: String,
    /// `native`, `via_connector`, `converted`, `converted_partial` or `unsupported`.
    pub verdict: String,
    /// Loader APIs the converted mod references that have no NeoForge equivalent yet.
    pub unresolved: Vec<String>,
    pub problems: Vec<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize, Type, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct UltiStatus {
    pub enabled: bool,
    pub core_version: Option<String>,
    pub jars: Vec<UltiJar>,
}

fn err(details: impl std::fmt::Display) -> Error {
    Error::io("ultiloader", details)
}

pub fn is_enabled(instance_dir: &Path) -> bool {
    instance_dir.join(PROFILE_FILE).is_file()
}

/// Whether this instance can become an UltiLoader instance.
pub fn check_eligible(instance: &InstanceFile) -> Result<()> {
    if instance.loader != LoaderKind::NeoForge || instance.mc_version != MINECRAFT {
        return Err(err(format!(
            "UltiLoader needs a NeoForge {MINECRAFT} instance (this one is {:?} {})",
            instance.loader, instance.mc_version
        )));
    }
    Ok(())
}

/// Turn a NeoForge 1.21.1 instance into an UltiLoader instance and install the components.
pub async fn enable(instance_dir: &Path, instance: &InstanceFile) -> Result<()> {
    check_eligible(instance)?;
    let profile = Profile {
        schema: 1,
        core_version: CORE_VERSION.into(),
        minecraft: MINECRAFT.into(),
    };
    let json = serde_json::to_vec_pretty(&profile).map_err(err)?;
    write_atomic(&instance_dir.join(PROFILE_FILE), &json).await?;
    ensure_components(&mods_dir(instance_dir)).await?;
    Ok(())
}

/// Before launch: repair components and convert any Forge jars added since the last launch.
/// A no-op for instances that are not UltiLoader instances.
pub async fn prepare_for_launch(app: &tauri::AppHandle, instance_dir: &Path) -> Result<()> {
    if !is_enabled(instance_dir) {
        return Ok(());
    }
    let mods = mods_dir(instance_dir);
    ensure_components(&mods).await?;
    let forge_jars = find_forge_jars(&mods).await?;
    if forge_jars.is_empty() {
        return Ok(());
    }
    let converter = ensure_converter(app).await?;
    crate::jre::ensure_jre(JRE_COMPONENT, app, |_, _, _| {}).await?;
    let java = crate::jre::java_executable_path(JRE_COMPONENT, app)?;
    for jar in forge_jars {
        convert_one(&java, &converter, &mods, &jar).await?;
    }
    Ok(())
}

/// The UltiLoader state of an instance: whether it is enabled, and every jar's verdict.
pub async fn status(instance_dir: &Path) -> Result<UltiStatus> {
    if !is_enabled(instance_dir) {
        return Ok(UltiStatus {
            enabled: false,
            core_version: None,
            jars: vec![],
        });
    }
    let profile: Option<Profile> = tokio::fs::read(instance_dir.join(PROFILE_FILE))
        .await
        .ok()
        .and_then(|b| serde_json::from_slice(&b).ok());
    let mods = mods_dir(instance_dir);
    let mut jars = Vec::new();
    let mut rd = match tokio::fs::read_dir(&mods).await {
        Ok(rd) => rd,
        Err(_) => {
            return Ok(UltiStatus {
                enabled: true,
                core_version: profile.map(|p| p.core_version),
                jars,
            })
        }
    };
    while let Some(entry) = rd
        .next_entry()
        .await
        .map_err(|e| Error::io(mods.display().to_string(), e))?
    {
        let path = entry.path();
        let name = entry.file_name().to_string_lossy().into_owned();
        if !name.ends_with(".jar") || COMPONENTS.iter().any(|c| c.file == name) {
            continue;
        }
        let report = mods
            .join(WORK_DIR)
            .join("reports")
            .join(format!("{name}.json"));
        let jar = match tokio::fs::read(&report)
            .await
            .ok()
            .and_then(|b| parse_report(&name, &b))
        {
            Some(j) => j,
            None => {
                let p = path.clone();
                let kind = tokio::task::spawn_blocking(move || sniff(&p))
                    .await
                    .map_err(err)?;
                UltiJar {
                    file_name: name,
                    loader: kind.loader().into(),
                    verdict: kind.verdict().into(),
                    unresolved: vec![],
                    problems: vec![],
                }
            }
        };
        jars.push(jar);
    }
    jars.sort_by(|a, b| a.file_name.cmp(&b.file_name));
    Ok(UltiStatus {
        enabled: true,
        core_version: profile.map(|p| p.core_version),
        jars,
    })
}

// ---- internals --------------------------------------------------------------

fn mods_dir(instance_dir: &Path) -> PathBuf {
    instance_dir.join(".minecraft").join("mods")
}

async fn ensure_components(mods: &Path) -> Result<()> {
    tokio::fs::create_dir_all(mods)
        .await
        .map_err(|e| Error::io(mods.display().to_string(), e))?;
    for c in &COMPONENTS {
        let dest = mods.join(c.file);
        if dest.is_file() {
            continue;
        }
        crate::network::download::download_no_emit_with(
            &full_url(c),
            &dest,
            (c.checksum)(),
            "ultiloader",
        )
        .await?;
    }
    Ok(())
}

async fn ensure_converter(app: &tauri::AppHandle) -> Result<PathBuf> {
    let dir = crate::paths::app_dir(app).map_err(err)?.join("ultiloader");
    tokio::fs::create_dir_all(&dir)
        .await
        .map_err(|e| Error::io(dir.display().to_string(), e))?;
    let dest = dir.join(CONVERTER.file);
    if !dest.is_file() {
        crate::network::download::download_no_emit_with(
            &full_url(&CONVERTER),
            &dest,
            (CONVERTER.checksum)(),
            "ultiloader",
        )
        .await?;
    }
    Ok(dest)
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum Sniffed {
    NeoForge,
    Fabric,
    Quilt,
    Forge,
    LegacyForge,
    Unknown,
}

impl Sniffed {
    fn loader(self) -> &'static str {
        match self {
            Sniffed::NeoForge => "neoforge",
            Sniffed::Fabric => "fabric",
            Sniffed::Quilt => "quilt",
            Sniffed::Forge => "forge",
            Sniffed::LegacyForge => "legacy_forge",
            Sniffed::Unknown => "unknown",
        }
    }
    fn verdict(self) -> &'static str {
        match self {
            Sniffed::NeoForge => "native",
            Sniffed::Fabric | Sniffed::Quilt => "via_connector",
            Sniffed::Forge => "pending_conversion",
            Sniffed::LegacyForge | Sniffed::Unknown => "unsupported",
        }
    }
}

/// Which loader a jar targets, from its metadata files. Mirrors the converter's detection.
fn sniff(path: &Path) -> Sniffed {
    let Ok(file) = std::fs::File::open(path) else {
        return Sniffed::Unknown;
    };
    let Ok(mut zip) = zip::ZipArchive::new(file) else {
        return Sniffed::Unknown;
    };
    let has = |zip: &mut zip::ZipArchive<std::fs::File>, n: &str| zip.by_name(n).is_ok();
    if has(&mut zip, "META-INF/neoforge.mods.toml") {
        return Sniffed::NeoForge;
    }
    if has(&mut zip, "quilt.mod.json") {
        return Sniffed::Quilt;
    }
    if has(&mut zip, "fabric.mod.json") {
        return Sniffed::Fabric;
    }
    if let Ok(mut toml) = zip.by_name("META-INF/mods.toml") {
        let mut s = String::new();
        let _ = toml.read_to_string(&mut s);
        let neo = s.lines().any(|l| {
            let l = l.trim();
            l.starts_with("modId") && (l.contains("\"neoforge\"") || l.contains("'neoforge'"))
        });
        return if neo {
            Sniffed::NeoForge
        } else {
            Sniffed::Forge
        };
    }
    if has(&mut zip, "mcmod.info") {
        return Sniffed::LegacyForge;
    }
    Sniffed::Unknown
}

async fn find_forge_jars(mods: &Path) -> Result<Vec<PathBuf>> {
    let mut out = Vec::new();
    let mut rd = match tokio::fs::read_dir(mods).await {
        Ok(rd) => rd,
        // No mods folder yet means there is nothing to convert.
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => return Ok(out),
        Err(e) => return Err(Error::io(mods.display().to_string(), e)),
    };
    while let Some(entry) = rd
        .next_entry()
        .await
        .map_err(|e| Error::io(mods.display().to_string(), e))?
    {
        let path = entry.path();
        if path.extension().and_then(|e| e.to_str()) != Some("jar") || !path.is_file() {
            continue;
        }
        let p = path.clone();
        if tokio::task::spawn_blocking(move || sniff(&p))
            .await
            .map_err(err)?
            == Sniffed::Forge
        {
            out.push(path);
        }
    }
    Ok(out)
}

async fn convert_one(java: &Path, converter: &Path, mods: &Path, jar: &Path) -> Result<()> {
    let name = jar
        .file_name()
        .map(|n| n.to_string_lossy().into_owned())
        .unwrap_or_default();
    let work = mods.join(WORK_DIR);
    let originals = work.join("originals");
    let reports = work.join("reports");
    for d in [&originals, &reports] {
        tokio::fs::create_dir_all(d)
            .await
            .map_err(|e| Error::io(d.display().to_string(), e))?;
    }
    let out = work.join(format!("{name}.converting"));
    let (code, stdout) = crate::process::run_ultiloader_converter(
        java,
        converter,
        &[
            "convert".into(),
            jar.display().to_string(),
            out.display().to_string(),
        ],
    )
    .await?;
    tokio::fs::write(reports.join(format!("{name}.json")), stdout.as_bytes())
        .await
        .map_err(|e| Error::io(reports.display().to_string(), e))?;
    match code {
        // Converted (fully or partially): original aside, converted jar under the original name.
        0 if out.is_file() => {
            let keep = originals.join(&name);
            tokio::fs::rename(jar, &keep)
                .await
                .map_err(|e| Error::io(jar.display().to_string(), e))?;
            tokio::fs::rename(&out, jar)
                .await
                .map_err(|e| Error::io(jar.display().to_string(), e))?;
            Ok(())
        }
        // Unsupported: NeoForge cannot load it, so move it out of the way instead of crashing the game.
        3 => {
            let keep = originals.join(&name);
            tokio::fs::rename(jar, &keep)
                .await
                .map_err(|e| Error::io(jar.display().to_string(), e))?;
            // Nothing was written for an unsupported mod; a leftover temp file is harmless.
            if let Err(e) = tokio::fs::remove_file(&out).await {
                crate::diag!("ultiloader: could not remove {}: {e}", out.display());
            }
            Ok(())
        }
        _ => Err(err(format!(
            "converting {name} failed (exit {code}): {}",
            stdout.trim()
        ))),
    }
}

fn parse_report(name: &str, bytes: &[u8]) -> Option<UltiJar> {
    let v: serde_json::Value = serde_json::from_slice(bytes).ok()?;
    let strings = |k: &str| -> Vec<String> {
        v.get(k)
            .and_then(|a| a.as_array())
            .map(|a| {
                a.iter()
                    .filter_map(|s| s.as_str().map(str::to_string))
                    .collect()
            })
            .unwrap_or_default()
    };
    Some(UltiJar {
        file_name: name.to_string(),
        loader: v.get("loader")?.as_str()?.to_string(),
        verdict: v.get("verdict")?.as_str()?.to_string(),
        unresolved: strings("unresolved"),
        problems: strings("problems"),
    })
}

async fn write_atomic(dest: &Path, bytes: &[u8]) -> Result<()> {
    let tmp = dest.with_extension("json.part");
    tokio::fs::write(&tmp, bytes)
        .await
        .map_err(|e| Error::io(tmp.display().to_string(), e))?;
    tokio::fs::rename(&tmp, dest)
        .await
        .map_err(|e| Error::io(dest.display().to_string(), e))
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;

    fn jar(dir: &Path, name: &str, entries: &[(&str, &str)]) -> PathBuf {
        let path = dir.join(name);
        let mut zip = zip::ZipWriter::new(std::fs::File::create(&path).unwrap());
        for (n, body) in entries {
            zip.start_file(*n, zip::write::SimpleFileOptions::default())
                .unwrap();
            zip.write_all(body.as_bytes()).unwrap();
        }
        zip.finish().unwrap();
        path
    }

    #[test]
    fn sniffs_each_loader() {
        let td = tempfile::tempdir().unwrap();
        let d = td.path();
        assert_eq!(
            sniff(&jar(d, "a.jar", &[("META-INF/neoforge.mods.toml", "")])),
            Sniffed::NeoForge
        );
        assert_eq!(
            sniff(&jar(d, "b.jar", &[("fabric.mod.json", "{}")])),
            Sniffed::Fabric
        );
        assert_eq!(
            sniff(&jar(d, "c.jar", &[("quilt.mod.json", "{}")])),
            Sniffed::Quilt
        );
        assert_eq!(
            sniff(&jar(
                d,
                "d.jar",
                &[("META-INF/mods.toml", "modId=\"forge\"")]
            )),
            Sniffed::Forge
        );
        assert_eq!(
            sniff(&jar(
                d,
                "e.jar",
                &[("META-INF/mods.toml", "    modId = \"neoforge\"")]
            )),
            Sniffed::NeoForge
        );
        assert_eq!(
            sniff(&jar(d, "f.jar", &[("mcmod.info", "[]")])),
            Sniffed::LegacyForge
        );
        assert_eq!(
            sniff(&jar(d, "g.jar", &[("readme.txt", "")])),
            Sniffed::Unknown
        );
    }

    #[test]
    fn parses_converter_report() {
        let r = br#"{"loader":"forge","verdict":"converted_partial","unresolved":["a.B"],"problems":[]}"#;
        let j = parse_report("x.jar", r).unwrap();
        assert_eq!(j.verdict, "converted_partial");
        assert_eq!(j.unresolved, vec!["a.B".to_string()]);
    }

    #[test]
    fn components_are_pinned() {
        for c in COMPONENTS.iter().chain(std::iter::once(&CONVERTER)) {
            match (c.checksum)() {
                Checksum::Sha1(h) => assert_eq!(h.len(), 40, "{}", c.file),
                Checksum::Sha256(h) => assert_eq!(h.len(), 64, "{}", c.file),
                other => panic!("unexpected checksum kind for {}: {other:?}", c.file),
            }
            assert!(full_url(c).starts_with("https://"));
        }
    }
}
