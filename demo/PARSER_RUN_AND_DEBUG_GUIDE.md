# KYC PDF parser: run and debug guide

All commands and paths below are for `C:\Projects\kycParsing2\demo`. The sibling `Nuvama_PMS` project is separate and was not changed.

## Project folders and key files

- `src/main/java/com/secmark/scrapper/BlobTriggerFunction.java` — local entry point, folder/single-file switch, sample input paths, and debug settings.
- `src/main/java/com/secmark/scrapper/api/service/PdfScrapper.java` — coordinates template selection, extraction, and result assembly.
- `src/main/java/com/secmark/scrapper/api/parser/ITextParser.java` — iText text extraction and Tabula table extraction/debug output.
- `src/main/resources/template.xml` — templates and field extraction rules. Nuvama modification rules are under `NuvamaModificationAddress`.
- `src/main/resources/application*.properties` — environment configuration.
- `target/` — Maven build output, including the runnable shaded JAR. Generated; do not edit source here.
- `output/` — project output/support folder; the local runner prints JSON to the console and does not save per-PDF JSON files.
- `pom.xml` — dependencies, Java release, and Maven build configuration (JDK 17).
- `PDF_PARSER_KT_GUIDE.md` and `CLAUDE.md` — broader technical references; this guide focuses on running and debugging the current Nuvama modification parser.

The input folder currently configured in the source is `C:\Users\mahek\Downloads\Modification Forms\Nuvama\modi2`.

## Choose folder or single-PDF mode

Edit the constants near the top of `BlobTriggerFunction.java`:

```java
private static final boolean RUN_SINGLE_FILE = true;
private static final String LOCAL_MODIFICATION_FOLDER = "...\\modi2";
private static final String LOCAL_MODIFICATION_FILE = LOCAL_MODIFICATION_FOLDER + "\\Address1.pdf";
```

- `RUN_SINGLE_FILE = true` calls `msain()` and parses only `LOCAL_MODIFICATION_FILE`.
- `RUN_SINGLE_FILE = false` calls `main()`'s folder loop and parses each `*.pdf` directly inside `LOCAL_MODIFICATION_FOLDER`.
- Change `LOCAL_MODIFICATION_FILE` to select a different single PDF. Change `LOCAL_MODIFICATION_FOLDER` to use a different input folder.
- The two paths are ordinary local input locations; they do not add or copy PDFs into the project.

## Run locally

From PowerShell, build with JDK 17:

```powershell
cd C:\Projects\kycParsing2\demo
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn clean package -DskipTests
```

Then run the shaded JAR:

```powershell
java -cp target\secmark-parser-function-app-1.0.0-SNAPSHOT-shaded.jar com.secmark.scrapper.BlobTriggerFunction
```

If `mvn` is not on `PATH`, invoke the installed `mvn.cmd` by its full path. The local runner prints each JSON result and a processed/skipped summary to the console. It does not write one JSON file per input.

## Debug iText or Tabula

In `BlobTriggerFunction.java`, these constants set the defaults:

```java
private static final boolean PRINT_TABULA = false;
private static final boolean PRINT_ITEXT = true;
private static final int DEBUG_PAGE = 2;
```

- Set `PRINT_ITEXT = true` to print iText text; set `PRINT_TABULA = true` to print Tabula tables.
- Set the other parser's flag to `false` to keep its output off.
- `DEBUG_PAGE` is 1-based. Set it to the page to inspect; `0` prints every page.
- The actual print commands are `printTabulaDebug()` and `printITextDebug()` in `ITextParser.java`. Their calls are made during extraction; leave the debug flags off for normal concise JSON output.

The same switches can be supplied on the Java command line, overriding source defaults:

```powershell
java -Dtabula.debug=true -Ditext.debug=false -Dparser.debug.page=2 `
  -cp target\secmark-parser-function-app-1.0.0-SNAPSHOT-shaded.jar `
  com.secmark.scrapper.BlobTriggerFunction
```

Use `-Dtabula.debug=true` to inspect table rows and `-Ditext.debug=true` to inspect text. `-Dparser.debug.page=0` prints all pages. These diagnostics can contain personal/account data, so keep them local and switch them off after checking.

## Where to add or change extraction rules

Edit `src/main/resources/template.xml` under `<template name="NuvamaModificationAddress">`:

- Text-based values use `engine="itext"`.
- Table values use `engine="tabula"` with page, table, row, and cell coordinates.
- Modification contact fields are on page 2, table 0: `existingMobileNumber`, `newMobileNumber`, `existingEmailID`, and `newEmailID`.
- Address rules, bank details/IFSC, identity fields, and proof-address fields are in the same template block. Keep the existing field names and only add/adjust rules needed for the source form.
- Verify a rule against Tabula/iText debug output for the specific page before relying on its row/cell positions; table coordinates can change when the PDF layout changes.

## Build/run troubleshooting

- `release version 17 not supported`: Maven is using an older JDK. Set `JAVA_HOME` and `PATH` to JDK 17, then rebuild.
- `Could not find or load main class`: run from `demo` and include the shaded JAR on `-cp`; do not run from the repository parent with a stale VS Code classpath file.
- Missing input: verify the configured folder/file path exists and that the folder contains PDFs.
- Missing extracted field: confirm template selection, then enable only the needed parser debug mode and page to inspect the source text/table coordinates.
