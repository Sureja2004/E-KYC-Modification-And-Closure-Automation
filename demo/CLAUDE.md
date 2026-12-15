# secmark-parser-function — Project Reference

Technical reference for working in this repo. This is a **rule-driven KYC PDF
data-extraction engine**: it takes a scanned/digital KYC (Know Your Client)
PDF submitted for a broking/demat account, extracts ~50+ fields (PAN, name,
DOB, address, bank details, nominee, FATCA, signatures, proof documents,
photo match, KRA verification...) using a mix of text extraction, regex, and
OCR, and posts the result as JSON to a downstream API that stores it against
the client's KYC record.

Current branch (`bajaj-v1`) is tuned for **Bajaj Broking's** KYC/AOF (Account
Opening Form) template specifically — see `src/main/resources/template.xml`.

## 1. Runtime shape — read this first, it's confusing

The class is named `BlobTriggerFunction` and the repo ships `host.json` /
`local.settings.json` (Azure Functions scaffolding), **but the actual handler
implements AWS's `RequestHandler<S3EventNotification, Context>`** and is
built as a shaded fat-jar via `maven-shade-plugin` for **AWS Lambda**,
triggered by an S3 `ObjectCreated` event. The Azure Functions files appear to
be leftover scaffolding from an earlier iteration / a different sibling
project and are **not** what actually runs in production. Don't be misled by
the name or the `host.json` — trace `pom.xml`'s shade plugin + `main()`
methods in `BlobTriggerFunction` to see the real entry points.

Flow:
1. A KYC PDF lands in an S3 bucket (e.g. `bajaj-kyc-pdf-files`).
2. S3 emits an `ObjectCreated` event → invokes this Lambda.
3. `BlobTriggerFunction.handleRequest()` downloads the object, skips `.json`
   keys, and calls `parsePdf()`.
4. `parsePdf()` calls `PdfScrapper.scrap()` (the actual extraction engine),
   serializes the `PdfScrapperResult` to JSON, and `post()`s it via a plain
   `RestTemplate` POST to a hardcoded downstream URL
   (`http://bajaj-kyc-web-env.bajajbroking.in/secmark-api/v1/kycdata`).
5. There is no queue/retry — a failed POST is only logged.

`BlobTriggerFunction` also has **two `main()`-style local test harnesses**
(`main`, and a disabled `msain` typo'd batch-runner) that read a PDF straight
off local disk and run the pipeline outside Lambda — this is the fastest way
to iterate locally (see §6).

## 2. The extraction engine (the actual interesting part)

Entry point: `PdfScrapper.scrap(byte[] pdfBytes, String fileName)` in
`api/service/PdfScrapper.java`.

```
scrap()
 ├─ proceed(fileName)              → calls secmark.azurewebsites.net kycprocessstatus API;
 │                                    throws DuplicateFoundException if already processed
 ├─ TemplateFinder.findTemplate()  → picks which <template> in template.xml matches this PDF
 ├─ ITextParser.parseAll()         → extracts raw text for every page into PAGE_TEXT / MAIN_PAGE maps
 ├─ ITextParser.findProofInformation() → finds the page range of attached proof docs (PAN/Aadhaar/bank proof scans)
 ├─ for each <field> in the template:
 │    findFieldValue() → dispatches per-rule to one of 8 "engines" (see §3)
 ├─ ProofService.matchProofs()     → cross-checks extracted name/father-name/account-number against the attached proof pages
 ├─ PdfExtraFieldReader.getEzxtraFields() → hardcoded page-number heuristics: KRA-verified page, PAN/Aadhaar/photo page numbers, correspondence-address-same-as-permanent flag
 ├─ photo-vs-PAN/Aadhaar face-match call (external ML API, API_PHOTO_MATCH)
 └─ physical-signature-page detection call (external ML API, API_SIGN_DETECT)
```

Output: `PdfScrapperResult` — a flat `List<FieldResult>` (fieldName, value,
pageNumber, label) plus some booleans/page numbers
(`kraVerified`, `pennyDrop`, `panCardPageNumber`, `physicalSignaturePage`...).

### Key classes

| Class | Role |
|---|---|
| `service/PdfScrapper` | Orchestrator. Loops template fields, dispatches per-engine, assembles `PdfScrapperResult`. |
| `service/TemplateFinder` | Loads `template.xml`, matches PDF to a `<template>` by looking for a marker string (`findTemplate/@text`) on a specific page. |
| `parser/ParserLogic` | The actual text-mining logic: regex extraction, "text N lines above/below anchor", RADIO/CHECKBOX special-character decoding, eSign signer-name lookup, unsigned-page detection, Indian state/city extraction. Pure static methods, no engine-specific I/O. |
| `parser/ITextParser` | iText5/7 + PDFBox based: page text extraction, PDF page splitting/rendering to PNG, Tabula table extraction, calls to external photo-match/signature-detect ML APIs. |
| `parser/TikaParser`, `parser/Tees4JParser` | Alternate text-extraction engines (Apache Tika, Tesseract-via-`OCRService`). Present but **not used by the current `bajaj` template** (only `itext` and `tabula` engines appear in `template.xml` on this branch). |
| `service/PdfExtraFieldReader` | Hardcoded page-number/marker-string heuristics for KRA verification, PAN/Aadhaar/photo page detection, correspondence-address flag. Tightly coupled to the Bajaj form's fixed page layout. |
| `service/ProofService` | Post-processing pass: verifies extracted name/father-name/bank-account-number actually appear on the attached proof-document pages. |
| `service/PdfSignatureInfo` | iText7 `SignatureUtil`-based digital signature (eSign) inspection — signer name, signed/unsigned pages. |
| `util/AzureOCRAPIUtility`, `util/OcrApiUtility` | Thin HTTP clients to external OCR services (custom Azure-hosted OCR API, and ocr.space via `OcrApiUtility.ocrApi2`). Used by the `azuerocr`/`ocrApi`/`*FullPage` engines (not active on this branch). |
| `util/CheckBoxUtils` | Loads `checkboxoptions.json` / `fieldsMapping.json` / `verifiedValueList.json` for checkbox-value normalization (used by templates that declare `fieldType="CHECKBOX"`). |
| `vo/Field`, `vo/Rule`, `vo/TemplateVO` | Parsed representations of `<field>`/`<rule>`/`<template>` XML nodes — built via reflection-free attribute-switch constructors (`new Field(NamedNodeMap)`). |
| `vo/FieldResult`, `vo/PdfScrapperResult` | Output model, serialized to JSON with Gson in `BlobTriggerFunction`. |

## 3. The rule engine — `template.xml`

`src/main/resources/template.xml` is the **single source of truth** for what
gets extracted and how. It is not validated against an XSD at runtime (the
validation method is commented out). Structure:

```xml
<scrapper>
  <findTemplate text="Know Your Client (KYC)" page="1" templateName="bajaj"/>
  <!-- ^ if page 1 of the PDF contains this text, use the "bajaj" template -->

  <template name="bajaj"
            mainPageText="Know Your Client (KYC)"      <!-- pages containing this text go into the MAIN_PAGE map, others just PAGE_TEXT -->
            proofInfoPageStartIndex="1"                 <!-- where to start scanning for the proof-docs section -->
            proofInfoLastPageText="Know Your Customer (KYC)">

    <field name="panNumber" engine="itext">
      <rules>
        <rule type="textAbove"
              pageNumber="FIRSTOCCURRNECE"   <!-- sic, typo preserved in code -- special value: scan all pages, take first match -->
              textOne="ID Proof for PAN exempt Cases"
              line="1"
              verifyText="IDENTITY DETAILS"  <!-- page must contain this text before the rule is even tried -->
              matches="[A-Z]{5}[0-9]{4}[A-Z]{1}">
        </rule>
      </rules>
    </field>
    ...
  </template>
</scrapper>
```

**One `<field>` can have multiple `<rule>`s** (tried in order, results
accumulate/first-hit-wins depending on `pageNumber` sentinel — see below).

### `pageNumber` special values (in `ParserLogic`/`PdfScrapper`)
- A literal number → only that page's text is searched.
- `"ANY"` → tries every page, **collects every match** into results.
- `"FIRSTOCCURRNECE"` (typo, intentional/kept for compat) → tries every page,
  **stops at the first match**.
- `"MAIN_PAGE"` → only used by the `teesract` engine; iterates pages that
  matched `mainPageText`.

### `engine` values and what they do
| engine | Meaning | Active on `bajaj-v1`? |
|---|---|---|
| `itext` | Extract raw page text (iText5), then run `ParserLogic.parse` (regex / above / below / eSign). | ✅ primary engine |
| `tabula` | Locate a table on the page (via Tabula/PDFBox), pull a specific `[table][row][cell]`, optionally search cells for `hintText`. Used for the "proof" verification pages (PAN verification record, etc.) and nominee tables. | ✅ used |
| `tika` | Apache Tika text extraction — **currently disabled**, `TikaParser.getText()` has its actual PDF-parsing lines commented out; always returns `null`. | ❌ dead code |
| `teesract` | OCR via a self-hosted Tesseract HTTP API (`OCRService`/`Tees4JParser`), for scanned/non-selectable pages. | ❌ not in current template |
| `ocrApi` / `ocrApiFullPage` | OCR via `OcrApiUtility` (custom OCR service driven by `API_OCR` env var). | ❌ not in current template |
| `azuerocr` / `AzureOcrFullPage` | OCR via a custom-hosted Azure OCR endpoint (`AzureOCRAPIUtility`, hardcoded URL). | ❌ not in current template |
| `eSignature` | Reads PDF digital-signature dictionary for signer name via `PdfSignatureInfo`. | possible, check template for `type="eSign"` rules |

### `rule/@type` (parsed in `ParserLogic.parse`)
- `regex` (default when no `type` given): `textOne(.*?)textTwo` or an explicit `expression` attribute, `Pattern.DOTALL`.
- `textAbove` / `textBelow`: line-anchor navigation — find a line containing
  `textOne`, then walk N lines up/down (`line` attribute). Supports
  `totalLinesToRead` (multi-line concat, e.g. addresses), `removeChars`,
  `removePreceedingChars`, `extractRegexText`, `matches` (validation regex).
- `eSign`: pulls the signer's common name off the PDF's cryptographic signature.
- `eSignMissingPageNos`: diffs all pages against signed-widget pages, returns list of unsigned page numbers.

### `field/@fieldType`
- `TEXT` (default) — value trimmed/validated as-is (or via `matches` regex).
- `RADIO` / `CHECKBOX` — the matched text is split on whitespace/`splitValuesBy`;
  each token is scanned for a special "checked" marker character
  (`field/@splitCharacter`, comma-separated list of candidates — OCR often
  renders tick-marks inconsistently); the marker's **position** in the token
  list maps via `field/@splitCharPositions` → `field/@valueOptions` to the
  actual selected value.

### Field-name-driven special-casing (a code smell to know about)
`ParserLogic.parse`/`fill` and `PdfScrapper.findFieldValueWithItext` contain
**hardcoded `if (field.getName().equals("..."))` branches** for particular
fields: `country`, `bankAccountName`, `correspondanceAddress`,
`dateOfBirth`, `state`, `city`, `proofPanFullName`, `kraVerified`,
`pennyDropVerified`. If you're adding a new field that needs bespoke
post-processing beyond what `Rule` attributes support, this is the
(unfortunately implicit) place it happens — grep both files for the field
name before assuming a rule attribute will do it.

## 4. Known tech debt / gotchas (don't get surprised)

- **Azure Functions scaffolding is vestigial** — see §1. `host.json`/
  `local.settings.json` are not wired to the real AWS Lambda entry point.
- **`ITextParser.getText()` swallows all extraction failures** and returns
  `""` rather than throwing — a font/encoding bug on one page silently
  yields no data for every field anchored on that page. There's a PDFBox
  fallback path for `ClassCastException` specifically (font issue) added in
  commit `bbf552b` ("Made PDF reading robust").
  There is a **second, independent field-name-keyed date-of-birth parser
  hardcoded in `ITextParser.parseTableData`** with its own list of accepted
  formats (`dd/MM/yyyy`, `yyyy/MM/dd`, `MM/dd/yyyy`) — different from the
  one in `ParserLogic.findLineBelow` (`dd/MM/yyyy` only). Keep them in sync
  if you touch DOB parsing.
- **Hardcoded absolute page numbers** in `PdfExtraFieldReader`
  (`KRA_VERIFIED_PAGE_NUMBER = 38`, `correspondanceAddressPageNumber = 15`) —
  these assume a fixed-length Bajaj AOF. A template variant with a different
  page count will silently miss these flags.
- **`ProofService.addField()` is a no-op** (body commented out) — the
  "Not found" fallback results for proof cross-checks are computed but
  never actually added to `results`.
- **Credentials/endpoints are hardcoded** in source and in
  `application-*.properties` (Kafka SASL password in
  `application.properties`, `secmark.azurewebsites.net` dedup-check URL in
  `PdfScrapper.proceed()`, OCR/photo-match API URLs). Environment-specific
  values are otherwise pulled from `System.getenv(...)` inconsistently
  (`API_OCR`, `API_PHOTO_MATCH`, `PHOTO_MATCH_SUCCESS`, `API_SIGN_DETECT`) —
  check env vars are set in the Lambda config before assuming a code path works.
- **Exceptions are broadly caught and only logged** throughout the pipeline
  (`catch (Exception e) { e.printStackTrace(); }`) — a single field's parse
  failure never aborts the run; the pipeline is designed to degrade
  gracefully to partial results.
- **`templateFields` cache in `PdfScrapper`** memoizes the parsed `List<Field>`
  per template name on the instance — fine for a single Lambda invocation,
  but note `PdfScrapper` is `new`'d fresh per `parsePdf()` call in
  `BlobTriggerFunction`, so this cache never actually persists across
  invocations in practice (each cold/warm Lambda call gets a new instance).
- Two duplicate/near-duplicate `main()` methods in `BlobTriggerFunction`
  hardcode a Windows dev path (`D:\trakiot\secmark\paytm\...`) — local-only,
  not for shipping.

## 5. Build

Maven, Java 8 target. `mvn package` runs `maven-shade-plugin` to produce a
fat jar (all dependencies bundled) suitable for direct upload as an AWS
Lambda deployment package.

```
mvn clean package
```

Notable dependencies: `itextpdf` 5.5.13.1 (legacy iText5 text extraction) +
`com.itextpdf:{kernel,forms,sign}` 7.1.11 (iText7, used for signatures/forms),
`pdfbox` 2.0.19 (rendering pages to images, fallback text extraction),
`tabula` 1.0.0 (table extraction), `aws-java-sdk-s3`/`aws-lambda-java-core`,
`spring-web` (only for `RestTemplate`, no actual Spring context is bootstrapped
despite `@Service` annotations scattered around — those are unused since
nothing wires a Spring `ApplicationContext`).

## 6. Local iteration

Fastest loop: edit `BlobTriggerFunction.main(String[] args)` (bottom of the
file) — it points at a local PDF path, runs `parsePdf()` end-to-end without
touching S3/Lambda, and posts to `http://localhost:8089/v1/kycdata` (point
a local stub server there, or just let the POST fail — the result JSON is
still logged before that call). There's also a batch variant (`msain`,
lowercase-swap-typo'd so it doesn't collide with the real `main`) that walks
a whole directory of PDFs and prints a field-comparison table — useful when
tweaking a rule and wanting to see its effect across many real sample PDFs
at once.

To test a template change: put a sample PDF locally, update the path in
`main()`, run it, inspect the printed JSON (`Gson.toJson(finalResult)`).

## 7. Adding a new field to an existing template

1. Find a good anchor string on the PDF (unique label text right before/after
   the value).
2. Add a `<field name="..." engine="itext">` under the right `<template>` in
   `template.xml`, with an appropriate rule type (`textBelow` is most common
   for form-style KYC PDFs).
3. If the value needs validation, add `matches="<regex>"`.
4. If it needs cleanup, use `removeChars`/`extractRegexText` before reaching
   for a hardcoded `if (field.getName()...)` branch in `ParserLogic` — only
   fall back to code changes for logic a `Rule` attribute genuinely can't express.
5. Run via the local `main()` harness (§6) against a few real sample PDFs —
   there is no automated test suite, so manual verification against sample
   PDFs is the only regression check today.
