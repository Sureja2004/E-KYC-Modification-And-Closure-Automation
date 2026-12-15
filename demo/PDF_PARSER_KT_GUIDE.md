# KT Guide: secmark-parser-function (PDF KYC Data Extraction)

This is a walkthrough document for onboarding juniors onto this codebase.
Read it top to bottom once, then use it as a reference while reading code.

---

## 1. What does this project actually do?

When a customer opens a demat/trading account with Bajaj Broking, they fill
out a **KYC form** (Know Your Client) — a PDF, often 40+ pages, that
contains their personal details (name, PAN, Aadhaar, DOB, address, bank
account, nominee details, FATCA declaration...) plus scanned copies of their
identity proof documents, plus a photo, plus a signature.

Someone (or some system) uploads this completed PDF to a file store (an AWS
S3 bucket). This project's job is:

> **Read that PDF automatically and pull out every field a human would
> otherwise have had to type into a database by hand.**

It does this *without* using AI/LLMs — it's a **rule-based extraction
engine**. Someone (a business analyst or engineer) looked at the fixed KYC
form layout once, wrote down "the PAN number is the line right below the
text `ID Proof for PAN exempt Cases`, on whichever page has `IDENTITY
DETAILS` on it, and it matches this regex" — and encoded that as an XML rule.
The engine then applies ~54 such rules to every incoming PDF and outputs
one JSON blob with everything it found, which gets POSTed to another API
that stores it in the client's record.

**Analogy:** think of it like a very strict, very literal intern who has
memorized exactly where every field sits on *one specific form layout*, and
who follows a checklist ("look for this label, take the text 2 lines below
it, check it looks like a phone number") for every single field — as opposed
to an AI that "understands" the document.

## 2. Why rules instead of AI/ML?

- The form layout is **fixed and known** (Bajaj's KYC form doesn't change
  shape often), so "text is always N lines below this label" is a reliable,
  deterministic rule — far cheaper and more auditable than an LLM call per
  field, and it doesn't hallucinate.
- Regulatory/compliance data (PAN, bank account numbers) benefits from
  **deterministic, explainable** extraction — you can point at the exact
  rule that produced a value.
- The tradeoff: **the rules are brittle**. If the form's wording or layout
  changes even slightly, the rule breaks silently (usually just returns
  `null` for that field rather than crashing). This is why the codebase has
  a lot of small `if (field.getName().equals("..."))` patches — real-world
  PDFs are messier than the happy path.

## 3. The big picture (data flow)

```mermaid
flowchart TD
    A["KYC PDF uploaded to S3 bucket\n(e.g. bajaj-kyc-pdf-files)"] --> B["S3 ObjectCreated event\ntriggers AWS Lambda"]
    B --> C["BlobTriggerFunction.handleRequest()"]
    C --> D["Download PDF bytes from S3"]
    D --> E["PdfScrapper.scrap(pdfBytes, filename)"]
    E --> F["Pick a template.xml <template>\nthat matches this PDF"]
    F --> G["Extract raw text from every page\n(iText)"]
    G --> H["Run every <field>'s rules\nagainst the extracted text"]
    H --> I["Cross-check name/account-number\nagainst attached proof-doc pages"]
    I --> J["Detect KRA-verified page,\nPAN/Aadhaar/photo pages,\nsignature page (hardcoded heuristics)"]
    J --> K["Call external ML APIs:\nphoto-face-match, signature-detect"]
    K --> L["Assemble PdfScrapperResult\n(list of FieldResult: name, value, page)"]
    L --> M["Serialize to JSON (Gson)"]
    M --> N["POST JSON to downstream\nkycdata API"]
```

**Note on naming:** the class is called `BlobTriggerFunction` and the repo
has Azure Functions config files (`host.json`) lying around — that's a
historical leftover. What actually runs today is an **AWS Lambda** function
subscribed to **S3** events. Don't let the Azure-sounding name confuse you.

## 4. The "template" concept — the heart of the system

Everything the engine knows about a specific KYC form is in one file:
**`src/main/resources/template.xml`**. Nothing else needs to change to
teach the system a new field — 95% of your work as a junior on this project
will be editing this XML file.

### 4.1 Step 1: Which template applies to this PDF?

```xml
<findTemplate text="Know Your Client (KYC)" page="1" templateName="bajaj"/>
```

Reads page 1's text; if it contains `"Know Your Client (KYC)"`, this PDF
uses the template named `bajaj`. (A project could define several
`<findTemplate>` entries to support multiple form layouts — e.g. different
brokers — and pick whichever one matches.)

### 4.2 Step 2: The template block

```xml
<template name="bajaj"
          mainPageText="Know Your Client (KYC)"
          proofInfoPageStartIndex="1"
          proofInfoLastPageText="Know Your Customer (KYC)">
    ... <field> entries ...
</template>
```

- `mainPageText` — pages that contain this text are considered "main form"
  pages (as opposed to attached proof-document scan pages) and get put in a
  separate lookup map (`MAIN_PAGE`).
- `proofInfoPageStartIndex` / `proofInfoLastPageText` — used to figure out
  where in the PDF the *attached proof documents* (scanned PAN card,
  Aadhaar, bank statement...) begin, so those pages can be cross-checked
  against the form's stated name/account number later.

### 4.3 Step 3: A field and its rule(s)

```xml
<field name="panNumber" engine="itext">
    <rules>
        <rule type="textAbove"
              pageNumber="FIRSTOCCURRNECE"
              textOne="ID Proof for PAN exempt Cases"
              line="1"
              verifyText="IDENTITY DETAILS"
              matches="[A-Z]{5}[0-9]{4}[A-Z]{1}">
        </rule>
    </rules>
</field>
```

Read this in English as:

> *"To find `panNumber`: look at every page that contains the phrase
> `IDENTITY DETAILS`. Find the line containing `ID Proof for PAN exempt
> Cases`. Take the line **1 line above** it. Only accept it if it matches
> the PAN-number regex pattern. Stop at the first page where this works."*

One field can have **multiple rules** — useful when different variants of
the form phrase the same field differently, or when you want a fallback.

### 4.4 The vocabulary you need to know

| XML attribute | Meaning |
|---|---|
| `engine` | *How* to read the text — see §5 below. |
| `rule/@type` | *Where* the value sits relative to an anchor label — `textAbove`, `textBelow`, `regex` (default), `eSign`, `eSignMissingPageNos`. |
| `rule/@pageNumber` | Which page(s) to search. A number, or `ANY` (search all, collect every match), or `FIRSTOCCURRNECE` *(sic — typo kept intentionally, matches the code)* (search all, stop at first match). |
| `rule/@verifyText` | The page must contain this text, otherwise the rule isn't even attempted on that page (a cheap page-relevance filter). |
| `rule/@textOne` / `@textTwo` | The anchor label(s). For `regex` type: value = whatever's between `textOne` and `textTwo`. For `textAbove`/`textBelow`: `textOne` is the anchor line to find. |
| `rule/@line` | How many lines above/below the anchor line to jump to. |
| `rule/@totalLinesToRead` | For multi-line values (e.g. a 3-line address) — concatenate this many lines starting at the anchor. |
| `rule/@matches` | A regex the final value must satisfy, else it's rejected (data-quality guard). |
| `rule/@removeChars` | Regex of characters/substrings to strip out of the raw match (form artifacts, tick marks, labels). |
| `rule/@expression` | Full custom regex, used instead of `textOne`/`textTwo` when the pattern is more complex than "between two markers". |
| `field/@fieldType` | `TEXT` (default), `RADIO`, or `CHECKBOX` — changes how the matched text is interpreted (see §5.3). |

## 5. The "engines" — how text actually gets read off the page

A PDF page's "text" isn't a single obvious thing — a form field might be
selectable text, or it might be a scanned image (needs OCR), or it might be
a checkbox rendered as a special glyph. That's why there isn't just one
"read the PDF" function — there are several **engines**, each suited to a
different kind of content. The `field/@engine` attribute picks one.

### 5.1 `itext` — the workhorse (used for almost every field on this branch)

Uses the iText5 library to pull the actual text layer out of the PDF page
(this works when the PDF has real selectable text, which most digitally
generated/e-signed KYC forms do). This text then gets handed to
`ParserLogic.parse()`, which applies the `rule/@type` logic (`textAbove`,
`textBelow`, `regex`, etc.) described above.

### 5.2 `tabula` — for tables

Some data (nominee details, PAN-verification records) sits in an actual
**table** on the page, not free-flowing text. `tabula` uses the Tabula
library to detect table grid lines and extract cells by
`[tableIndex][rowIndex][cellIndex]` co-ordinates (or by searching cells for
a `hintText` string if you don't know the exact coordinates up front).

```xml
<field name="proofPanFullName" engine="tabula">
    <rules>
        <rule verifyText="PAN VERIFICATION RECORD"
              tableIndex="0" rowIndex="4" cellIndex="1">
        </rule>
    </rules>
</field>
```

### 5.3 OCR engines — `teesract`, `ocrApi`, `azuerocr` (not active on this branch, but present in the code)

When a page is a **scanned image** (e.g. the attached photocopy of a PAN
card), there's no text layer to extract — the "text" is just pixels. These
engines render the page to an image and send it to an OCR service
(self-hosted Tesseract, or a hosted OCR HTTP API) which returns recognized
text, then hand that text to the same `ParserLogic.parse()` logic. They're
slower and less reliable than `itext` (OCR misreads characters), which is
why they're only used where there genuinely is no text layer.

> On the current `bajaj-v1` branch, `template.xml` only uses `itext` and
> `tabula` — the OCR engines exist in the code (and get exercised for the
> photo/proof-page matching logic elsewhere in `PdfScrapper`) but aren't
> wired into this particular template's field rules.

### 5.4 `eSignature` — digital signatures

Reads the PDF's cryptographic signature metadata (not OCR/text at all) to
get the legal signer's name, via iText7's `SignatureUtil`.

### 5.5 `RADIO` / `CHECKBOX` field types — a special case worth understanding

Some form values are choices marked with a tick (✓) rather than typed text
— e.g. Gender: Male / Female / Other, with a checkmark next to the selected
one. OCR/text extraction of a tick mark is unreliable (it might come out as
`✔`, `ü`, `*`, or something else depending on the PDF renderer/OCR engine).
So the approach is:

1. Extract the whole line of options as text (e.g. `Male ü Female Other`).
2. Split it into tokens.
3. Look for *any* of a list of "this might be a tick mark" characters
   (`field/@splitCharacter`, comma-separated, because OCR is inconsistent).
4. Note *which position* in the token list the tick character showed up at
   (`field/@splitCharPositions`).
5. Map that position to the actual answer (`field/@valueOptions`).

```xml
<field name="gender" fieldType="RADIO"
       splitCharacter="ü,✔"
       splitCharPositions="0,1,2"
       valueOptions="M,F,O">
```

If the tick shows up at token position `1`, the value is `F`.

## 6. Code walkthrough — following one field end to end

Let's trace `panNumber` from PDF bytes to final JSON.

1. **`BlobTriggerFunction.parsePdf()`** receives raw PDF bytes, creates a
   `PdfScrapper`, calls `scrap(pdfBytes, filename)`.
2. **`PdfScrapper.scrap()`**:
   - `TemplateFinder.findTemplate(pdfBytes)` reads page 1, matches the
     `bajaj` template, returns a `TemplateVO`.
   - `ITextParser.parseAll()` extracts text for *every page up front* into
     a `Map<pageNumber, pageText>` (`PAGE_TEXT`), so individual field rules
     don't each re-parse the PDF.
   - The template's `<field>` XML nodes are converted into `Field`/`Rule`
     Java objects (`getAllFields()` → `findField()`), and cached.
   - For each `Field`, `findFieldValue()` looks at `field.getEngine()` and
     dispatches — for `panNumber`, engine is `itext`, so
     `findFieldValueWithItext()` runs.
3. **`findFieldValueWithItext()`**: sees `rule.getPageNumber() ==
   "FIRSTOCCURRNECE"`, so it calls `iTextParser.parseAny(field, rule,
   pdfBytes, PAGE_TEXT)`, which tries every page and returns the **first**
   non-null match.
4. **`ParserLogic.parse(text, rule, field, ...)`**: `rule.getType() ==
   "textAbove"`, so it calls `findLineAbove()`:
   - Scans `text` line by line, buffering each line into a small
     `Map<lineIndex, lineText>`.
   - When it finds a line containing `textOne` ("ID Proof for PAN exempt
     Cases"), it jumps back `line` (1) lines to get the candidate value line.
   - Validates the candidate against `rule.getMatches()`
     (`[A-Z]{5}[0-9]{4}[A-Z]{1}` — the standard PAN format).
   - If it matches, wraps it in a `FieldResult` via `fill()`.
5. Back in `PdfScrapper`, the `FieldResult` is appended to `results`.
6. After all fields are processed, `pdfScrapperResult.setFieldResults(results)`.
7. `BlobTriggerFunction` filters out blank/`"null"` results, serializes
   with Gson, and POSTs the JSON to the downstream KYC API.

## 7. Key files map

```
src/main/java/com/secmark/scrapper/
├── BlobTriggerFunction.java          # AWS Lambda entry point + local test main()s
└── api/
    ├── service/
    │   ├── PdfScrapper.java          # ⭐ orchestrator — start reading here
    │   ├── TemplateFinder.java       # picks a <template> from template.xml
    │   ├── PdfExtraFieldReader.java  # hardcoded page-number heuristics (KRA, PAN/Aadhaar/photo pages)
    │   ├── ProofService.java         # cross-checks name/account-number vs attached proof pages
    │   └── PdfSignatureInfo.java     # digital signature / eSign inspection
    ├── parser/
    │   ├── ParserLogic.java          # ⭐ the actual text-mining rules (regex, above/below, radio/checkbox)
    │   ├── ITextParser.java          # ⭐ iText/PDFBox/Tabula text & table extraction, page-to-image rendering
    │   ├── TikaParser.java           # Apache Tika engine (currently disabled/dead)
    │   └── Tees4JParser.java         # Tesseract OCR engine wrapper
    ├── util/                         # OCR HTTP clients, checkbox option lookups, enums, helpers
    └── vo/                           # plain data classes: Field, Rule, TemplateVO, FieldResult, PdfScrapperResult...
src/main/resources/
├── template.xml                      # ⭐⭐⭐ THE FILE — all field extraction rules live here
├── checkboxoptions.json              # per-page checkbox option lists
├── fieldsMapping.json                # normalizes extracted values to standard codes (e.g. "MALE" → "M")
└── verifiedValueList.json            # accepted values for a "verified" checkbox state
```

## 8. Glossary

| Term | Meaning |
|---|---|
| **KYC** | Know Your Client — the regulatory identity-verification form. |
| **AOF** | Account Opening Form. |
| **PAN** | Permanent Account Number — India's taxpayer ID, format `AAAAA9999A`. |
| **KRA** | KYC Registration Agency — a central registry; "KRA verified" means the client's KYC was already validated centrally. |
| **eSign / e-Sign** | Aadhaar-based digital signing of the PDF (as opposed to a physical wet-ink signature scan). |
| **Penny drop** | Bank account verification method: a small amount (e.g. ₹1) is credited to the account to confirm it's real and matches the account holder's name. |
| **Proof pages / proof documents** | The scanned copies of ID/address/bank proof attached at the end of the KYC PDF, used to cross-verify the typed-in form data. |
| **iText / iText5 / iText7** | A Java PDF library. This project uses both the old (v5, `com.itextpdf.text.*`) and new (v7, `com.itextpdf.kernel.*`) APIs side by side — they're different, non-interoperable package trees, don't assume v5 idioms work with v7 classes or vice versa. |
| **PDFBox** | Apache's PDF library — used here mainly for rendering a PDF page to a PNG image (for OCR/ML calls) and as a text-extraction fallback. |
| **Tabula** | A table-extraction library (used for grid/table data like nominee lists). |
| **Tika** | Apache's generic document-parsing library — present in this codebase but not currently active. |
| **OCR** | Optical Character Recognition — reading text out of an image/scanned page. |
| **Tesseract** | An open-source OCR engine, accessed here via a self-hosted HTTP wrapper API. |
| **FieldResult** | The output shape for one extracted value: which field, what value, which page, which label. |
| **Template** | The XML ruleset describing one specific PDF form layout. |

## 9. Common junior tasks & how to approach them

### "Add extraction for a new field on the existing Bajaj form"
1. Open the actual sample PDF, find the label text right next to the value.
2. Check if it's a text field, a table cell, or a radio/checkbox — that
   decides `engine` and `fieldType`.
3. Add a `<field>` in `template.xml` under `<template name="bajaj">`
   modeled on a similar existing field.
4. Test locally (see §10) against a handful of real sample PDFs — this
   codebase has **no automated test suite**, manual spot-checking against
   sample PDFs is the actual QA process today.

### "A field is coming back blank/null for some PDFs"
Work backward through the same code path as §6:
- Is the page actually being found (`verifyText` matches)?
- Print/log the raw page text (`PAGE_TEXT.get(pageNumber)`) and eyeball
  whether the anchor text (`textOne`) is really there — OCR/PDF text
  extraction sometimes mangles spacing, line breaks, or special characters.
- Is `matches` regex too strict for a slightly different real-world value?
- Check `ParserLogic` for a field-name-specific hardcoded branch that might
  be interfering (search for the field name as a string literal).

### "The extracted value has junk characters in it"
Use `rule/@removeChars` (regex of what to strip) before reaching for a code
change — this is the intended, template-only way to clean up values.

## 10. Running it locally (no AWS/S3 needed)

At the bottom of `BlobTriggerFunction.java` there's a plain `main(String[]
args)` method. It:
1. Points at a PDF file on local disk (edit the hardcoded path).
2. Calls `parsePdf()` directly — the exact same code path Lambda would run.
3. Attempts to POST the result to `http://localhost:8089/v1/kycdata` (fine
   if that fails locally — the JSON is already logged before the POST).

This is by far the fastest way to test a `template.xml` change: point it at
a sample PDF, run the `main()` method from your IDE, read the printed JSON.

There's also a batch-mode variant (a second, disabled `main`-like method
further up the file) that loops over a whole folder of sample PDFs and
prints a name×field comparison table — handy for checking a rule change
doesn't regress other PDFs when you only have one sample handy for the bug
you're fixing.

## 11. What NOT to worry about right now

- The Azure Functions files (`host.json`, `local.settings.json`) — vestigial, not live.
- `TikaParser` / OCR engines (`teesract`, `ocrApi`, `azuerocr`) — present but
  unused by the current template; only matters if a future template needs
  them for scanned (non-text-layer) forms.
- The `@Service`/`@Autowired` Spring annotations scattered around — no
  Spring `ApplicationContext` is actually bootstrapped anywhere in this
  codebase; everything is plain `new X()`. Don't assume dependency injection
  is happening.
