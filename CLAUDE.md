# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build

- Java 21 baseline since v2.0.0 (`java.version` set in the root POM, overriding the Java 17 of `com.helger:parent-pom`); CI builds on 21 and 25 and deploys snapshots from 21.
- `mvn clean install` builds everything; the CLI fat jar is `peppol-bis-to-zugferd-cli/target/peppol-bis-to-zugferd-cli-full.jar`.
- Single test (JUnit 4): `mvn -pl peppol-bis-to-zugferd-lib test -Dtest=PeppolToZugferdConverterTest`
- phive 13 / phive-rules 5.x: `ValidationExecutionManager.executeValidation` takes no `IValidityDeterminator` any more; the 2-argument form uses `ValidationContext.createDefault ()`.

## Architecture

- This is the opposite direction of the sibling project `../zugferd-to-peppol-bis`; keep both structurally aligned.
- `peppol-bis-to-zugferd-lib` is thin glue: phive-rules-peppol (input validation) → en16931-ubl2cii (UBL 2.1 → CII D16B) → phive-rules-xrechnung (CII validation, VESID determined by DDD from BT-24) → phlox (PDF/A-3b rendering, CII embedded as `xrechnung.xml`) → kaltblut (hybrid PDF validation). `peppol-bis-to-zugferd-cli` is a picocli wrapper around it.
- en16931-ubl2cii copies BT-24 and BT-23 from the UBL and has no setter to override them, so `PeppolToZugferdConverter._enrichCII` replaces both on the JAXB CII after the conversion with the XRechnung Customization ID (`PeppolToZugferdSettings.getXRechnungCustomizationID ()`, prefix from phlox `EFacturXConformanceLevel.XRECHNUNG`, version configurable, default `3.0`).
- The phlox Factur-X embedding requires the explicit conformance level `XRECHNUNG` (`PdfEmbeddedSource.withConformanceLevel`), and PDF/A requires embedded fonts - Roboto from `ph-fonts-roboto` is the default.
- The created PDF is validated by kaltblut without the German downgrade (`setApplyDeDowngrade (false)`), because what this project creates must be valid without relaxation.
- Mapping bugs (UBL → CII), rendering bugs and hybrid PDF bugs belong upstream in en16931-ubl2cii, phlox or kaltblut. Do not patch them locally in this repo.
- Never invent XRechnung data that Peppol BIS Billing 3 does not carry (e.g. seller contact BG-6, buyer reference BT-10). It is only filled from explicit settings and only where the CII lacks it - see the table in `README.md`.
- `PeppolBisBillingValidator` takes the VESIDs from a dated class (`PeppolValidation2026_11`) and resolves them with the `LATEST_ACTIVE` pseudo version. When phive-rules-peppol ships a newer release class, switch to it.
- The library depends only on `kaltblut-core`, which has no PDF/A-3 validator (only an INFORMATION finding). `kaltblut-verapdf` provides it via ServiceLoader; the CLI includes it and the shade plugin needs `ServicesResourceTransformer` for that.

## Runtime version

The library version is available at runtime via `com.helger.peppol2zugferd.CPeppolBisToZugferdVersion.BUILD_VERSION` (and `BUILD_TIMESTAMP`), read via ph-commons `BuildVersionInfo` from `peppol-bis-to-zugferd-lib/src/main/resources/peppol-bis-to-zugferd-version.properties`, which Maven filters (`${project.version}`, `${maven.build.timestamp}`). The `peppol-bis-to-zugferd-lib` POM filters `*.properties` resources only - do not add other `.properties` files there containing `${...}` that must stay literal.

## Docker

- `peppol-bis-to-zugferd-cli/Dockerfile` (Temurin 25 JRE, `WORKDIR /data`) always downloads `peppol-bis-to-zugferd-cli-<VERSION>-shaded.jar` from the GitHub release `peppol-bis-to-zugferd-parent-pom-<VERSION>`, never from `target/`. Image `phelger/peppol-bis-to-zugferd`, built and pushed manually with `docker/build-all.sh [version]` (amd64 + arm64); the default version is a constant in the script - bump it on release. No CI.
- The image build has a training run for the JDK 25 AOT cache (`-XX:AOTCacheOutput`, used via `-XX:AOTCache` in the `ENTRYPOINT`); its JVM options must stay identical to those of the `ENTRYPOINT`. It converts `peppol-Vat-category-S.xml` downloaded from the phlox tag `phlox-parent-pom-0.6.1` and must end with exit code 0, otherwise the image build fails.

## Tests

- There are no test files in this repo: the inputs are the Peppol BIS Billing 3 samples of the `phlox-testfiles` jar.
- Tests run the real Peppol (input), XRechnung (CII) and kaltblut incl. veraPDF (PDF) validation and tolerate specific rule IDs via allow-lists. On a new failure, fix the conversion first; extend an allow-list only for data the source invoice genuinely lacks, and state why in a comment.
- `PeppolToZugferdRoundTripTest` converts the created PDF back with `zugferd-to-peppol-bis-lib` (test scope) and requires a valid Peppol UBL. Both projects must use the same phive major version (binary API breaks), so on a phive major update release `zugferd-to-peppol-bis` first and use its release here instead of a SNAPSHOT.

## Release notes

- No wiki checkout exists, so "News and noteworthy" lives in `README.md`.
