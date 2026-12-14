# peppol-bis-to-zugferd

<!-- ph-badge-start -->
[![Sonatype Central](https://maven-badges.sml.io/sonatype-central/com.helger.peppol2zugferd/peppol-bis-to-zugferd-parent-pom/badge.svg)](https://maven-badges.sml.io/sonatype-central/com.helger.peppol2zugferd/peppol-bis-to-zugferd-parent-pom/)
[![javadoc](https://javadoc.io/badge2/com.helger.peppol2zugferd/peppol-bis-to-zugferd-lib/javadoc.svg)](https://javadoc.io/doc/com.helger.peppol2zugferd/peppol-bis-to-zugferd-lib)

> If this project saved you some time or made your day a little easier, a star would mean a lot — it helps others find it too.
<!-- ph-badge-end -->

Converts a **Peppol BIS Billing 3** UBL invoice or credit note to a **ZUGFeRD / Factur-X** hybrid invoice (PDF/A-3 with embedded CII XML) with the profile **XRECHNUNG**.
The PDF is rendered from the invoice data, and the CII is embedded as `xrechnung.xml`.

![Peppol BIS Billing 3 UBL XML is converted to a ZUGFeRD / Factur-X PDF/A-3 with the embedded CII XML in the profile XRECHNUNG](docs/conversion.svg)

Attachments of the invoice (BG-24, e.g. a timesheet) are part of the embedded CII and are also embedded as separate files into the PDF (AFRelationship `Supplement`), so that a PDF viewer shows them.
The separate files can be disabled (`--no-embed-attachments`, `setEmbedAttachments (false)`).

![Peppol BIS Billing 3 UBL XML with an embedded attachment is converted to a ZUGFeRD / Factur-X PDF/A-3 whose embedded CII contains the attachment, and the attachment is also embedded as separate file](docs/conversion-attachment.svg)

See the [example](#example) for an input and the created PDF.

This is the opposite direction of [zugferd-to-peppol-bis](https://github.com/phax/zugferd-to-peppol-bis).

It glues together existing projects:

| Step | Project | Purpose |
| ---- | ------- | ------- |
| 1 | [phive-rules](https://github.com/phax/phive-rules) | Validate the UBL against the Peppol BIS Billing 3 rules (`phive-rules-peppol`) |
| 2 | [en16931-ubl2cii](https://github.com/phax/en16931-ubl2cii) | Convert UBL 2.1 to CII D16B |
| 3 | [ddd](https://github.com/phax/ddd) and [phive-rules](https://github.com/phax/phive-rules) | Determine the validation rules of the CII and validate it against the XRechnung rules (`phive-rules-xrechnung`) |
| 4 | [phlox](https://github.com/phax/phlox) | Render the PDF/A-3 and embed the CII (Factur-X / ZUGFeRD XMP metadata) |
| 5 | [kaltblut](https://github.com/phax/kaltblut) | Validate the hybrid PDF, including PDF/A-3 via veraPDF |

## Modules

Requires Java 21 and Maven.

| Module | Content |
| ------ | ------- |
| `peppol-bis-to-zugferd-lib` | The library (`com.helger.peppol2zugferd`) |
| `peppol-bis-to-zugferd-cli` | The command line client based on picocli; produces the fat JAR `peppol-bis-to-zugferd-cli-full.jar` |

```shell
mvn clean install
java -jar peppol-bis-to-zugferd-cli/target/peppol-bis-to-zugferd-cli-full.jar --help
```

## What happens

1. The UBL is read. Only a UBL 2.1 Invoice or Credit Note with the Peppol BIS Billing 3 Customization ID (BT-24) `urn:cen.eu:en16931:2017#compliant#urn:fdc:peppol.eu:2017:poacc:billing:3.0` is accepted.
2. The UBL is validated against the currently active Peppol BIS Billing 3 rules via phive.
3. The UBL is converted to CII D16B.
   Embedded attachments (BG-24) are part of the CII.
4. The following values are set, independent of what the UBL contained:
   * BT-24 Customization ID: `urn:cen.eu:en16931:2017#compliant#urn:xeinkauf.de:kosit:xrechnung_3.0`
   * BT-23 Business process type: the same value as BT-24
   
   The XRechnung version (`3.0`) can be configured.
5. Optionally a buyer reference is set, but only if the CII does not contain one (see below).
6. The CII is validated against the XRechnung rules. They are determined by DDD from the Customization ID, so the CII is rejected if no rules are available for the configured XRechnung version.
7. The PDF/A-3b is rendered with phlox using the embedded font Roboto.
   The CII is embedded as `xrechnung.xml` with the AFRelationship `Alternative` and the Factur-X XMP metadata with the conformance level `XRECHNUNG`.
   The embedded attachments of the invoice are also embedded as separate files with the AFRelationship `Supplement`, unless disabled.
8. The PDF is validated with kaltblut (country `DE` by default, without the German downgrade of findings).

The processing stops if the input cannot be read or is not Peppol BIS Billing 3, if the conversion fails or if no XRechnung rules are available.
Validation errors of the input, the CII or the PDF do not stop the processing, but the result is not successful.

### Data that Peppol BIS Billing 3 does not require

XRechnung requires some information that Peppol BIS Billing 3 treats as optional.
The converter does not make up values - the XRechnung validation fails if they are missing:

| Rule | Missing information | CLI option | Library setting |
| ---- | ------------------- | ---------- | --------------- |
| BR-DE-15 | Buyer reference (BT-10, e.g. the Leitweg-ID). Peppol also accepts an order reference (BT-13) instead. | `--buyer-reference ref` | `setDefaultBuyerReference` |
| BR-DE-2 | Seller contact (BG-6) | - | - |

Other problems of the source document (e.g. a missing VAT category rate for the VAT category `O`, BR-DE-14) are reported by the XRechnung validation and need to be fixed in the source.

## Example

The input is the Peppol BIS Billing 3 sample invoice [`peppol-Vat-category-S.xml`](https://github.com/phax/phlox/blob/phlox-parent-pom-0.6.1/phlox-testfiles/src/main/resources/external/en16931/2017/ubl/invoice/peppol-Vat-category-S.xml) of phlox.
It was converted with

```shell
java -jar peppol-bis-to-zugferd-cli-full.jar peppol-Vat-category-S.xml
```

and results in:

* [`peppol-Vat-category-S.pdf`](docs/example/peppol-Vat-category-S.pdf) - the ZUGFeRD / Factur-X hybrid invoice (PDF/A-3b, 3 pages)
* [`peppol-Vat-category-S-xrechnung.xml`](docs/example/peppol-Vat-category-S-xrechnung.xml) - the CII embedded in the PDF as `xrechnung.xml`, extracted for reference

The first page of the PDF:

<img src="docs/example/peppol-Vat-category-S.png" alt="First page of a PDF created from a Peppol BIS Billing 3 sample invoice" width="480">

## CLI

```shell
java -jar peppol-bis-to-zugferd-cli-full.jar \
     --buyer-reference 04011000-12345-34 \
     -o out invoice1.xml invoice2.xml
```

For each `name.xml` the file `name.pdf` is written to the output directory (default: the directory of the XML), but only if everything is valid.
The exit code is `0` if all files succeeded, otherwise `1`.

| Option | Meaning |
| ------ | ------- |
| `-o`, `--output-dir` | Output directory |
| `--xrechnung-version` | XRechnung version of the created CII (default `3.0`) |
| `--buyer-reference` | See above |
| `--no-embed-attachments` | Do not embed the attachments of the invoice (BG-24) as separate files into the PDF |
| `-c`, `--country` | Country specific kaltblut carrier rules for the created PDF (default `DE`) |
| `--no-pdfa` | Skip the PDF/A-3 validation of the created PDF |
| `--no-input-validation` | Skip the Peppol BIS Billing 3 validation of the input |
| `--no-result-validation` | Skip the validation of the created CII (XRechnung) and PDF (kaltblut) |
| `--force-output` | Write the PDF even if a validation reports errors |

### Docker

`peppol-bis-to-zugferd-cli/Dockerfile` builds an image with the client (Eclipse Temurin 25 JRE); the arguments of `docker run`
after the image name are passed to the client. Mount the files to work on to `/data`, the working directory of the image:

```shell
docker run --rm -v "$PWD:/data" phelger/peppol-bis-to-zugferd \
       --buyer-reference 04011000-12345-34 \
       -o out invoice.xml
```

Only files below the mounted folder are visible. The exit code of the client is the exit code of `docker run`.

`docker/build-all.sh [version]` (run from `docker/`) builds the image `phelger/peppol-bis-to-zugferd` of a released version for linux/amd64 and
linux/arm64 and pushes it, tagged `<version>` and `latest`; without the parameter, the version set in the script is used.
The `Dockerfile` (build argument `VERSION`, required) always downloads `peppol-bis-to-zugferd-cli-<version>-shaded.jar` from the GitHub
release of the tag `peppol-bis-to-zugferd-parent-pom-<version>`. A local build is never used, so that no local files end up in the image.
Pushing needs a `docker login` first. The image contains an AOT cache of JDK 25 (classes loaded and linked ahead of time), created when the image is built
by a training run (the conversion of a Peppol test file of phlox) - every run starts considerably faster.

## Library

```java
final PeppolToZugferdSettings aSettings = new PeppolToZugferdSettings ().setDefaultBuyerReference ("04011000-12345-34");
final PeppolToZugferdResult aResult = new PeppolToZugferdConverter (aSettings).convert (Files.readAllBytes (Path.of ("invoice.xml")));
if (aResult.isSuccess ())
{
  Files.write (Path.of ("invoice.pdf"), aResult.getPDF ());
}
else
{
  // aResult.getRejectionReason ()   - not Peppol BIS Billing 3, conversion failed etc.
  // aResult.getInputResult ()       - Peppol BIS Billing 3 validation of the input
  // aResult.getConversionErrors ()  - UBL to CII problems
  // aResult.getCIIResult ()         - XRechnung validation of the created CII
  // aResult.getHybridResult ()      - kaltblut validation of the created PDF
}
```

The library depends on `kaltblut-core` only, which has no PDF/A-3 validator built in.
Add `com.helger.kaltblut:kaltblut-verapdf` to your classpath to get the PDF/A-3 check of the created PDF; otherwise kaltblut only records an INFORMATION finding.
The CLI already includes it.

## Limitations

* Only Peppol BIS Billing 3 UBL 2.1 (EN 16931:2017) is supported, because ZUGFeRD / Factur-X with the profile XRECHNUNG uses CII D16B.
* Only plain UBL is supported, not UBL wrapped in an SBDH.
* The PDF is always rendered from the invoice data. A PDF contained in the UBL (BG-24) is not used as the visual representation.

# News and noteworthy

v2.0.0 - 2026-12-14
* Requires Java 21 as the minimum
* Updated to phive 13.0.2 and phive-rules 5.1.3
* Updated to ddd 1.0.0 and ph-pdf-layout 8.5.0
* The Peppol BIS Billing 3 input is validated with the VESIDs of the phive-rules-peppol release `PeppolValidation2026_11`
* Requires at least ph-commons 12.9.2
* Added the new class `CPeppolBisToZugferdVersion` in `peppol-bis-to-zugferd-lib` with the constants `BUILD_VERSION` and `BUILD_TIMESTAMP`, read from the build-time generated `peppol-bis-to-zugferd-version.properties`

v1.0.0 - 2026-12-09
* Initial version
  Contains a library and a command line client
* Added a Docker image `phelger/peppol-bis-to-zugferd` of the command line client (`peppol-bis-to-zugferd-cli/Dockerfile`, `docker/build-all.sh`)

# My courtesy

[![Donate](https://img.shields.io/badge/Donate-PayPal-blue.svg)](https://www.paypal.me/philiphelger)

---

My personal [Coding Styleguide](https://github.com/phax/meta/blob/master/CodingStyleguide.md) |
It is appreciated if you star the GitHub project if you like it.