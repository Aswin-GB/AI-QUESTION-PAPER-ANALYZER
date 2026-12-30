# PaperIQ — AI Question Paper Difficulty Analyzer

PaperIQ is a full-stack academic assessment dashboard. Upload a question paper, review extracted questions, and inspect explainable Bloom-level and difficulty predictions. Analyses, teacher corrections, and report data are persisted in the configured database.

> The classifier is a deterministic, rule-based decision-support heuristic—not a trained language model. Teachers should review ambiguous predictions.

## Architecture

```text

       ▼
Spring Boot REST API (backend/src/main/java/com/paperiq/)
  ├─ document extraction: PDFBox, Apache POI, optional Tesseract OCR
  ├─ question parser and configurable rule-based classifier
  ├─ JPA entities, repositories, history, dashboard and review workflows
  └─ PDFBox PDF + Apache POI Excel report generation
       │
       ▼
H2 file database by default; MySQL 8 supported by environment configuration
```

### Project structure

```text
backend/src/main/java/com/paperiq/
  domain/       PaperAnalysis, Question, BloomLevel, Difficulty
  repository/   Spring Data JPA repositories
  service/      extraction, parsing, classification, analysis and reports
  web/          REST controllers, DTOs and API error handling
backend/src/main/resources/
  application.properties
  db/schema-mysql.sql
backend/src/test/java/com/paperiq/
src/            React application and responsive dashboard styles
pom.xml         Spring Boot Maven build
package.json    React/Vite build
```

## Requirements

- Java 21 (Java 17 is supported by Spring Boot but this project targets 21)
- Maven 3.9+
- Node.js 20+ and npm
- MySQL 8 only if using MySQL instead of the default embedded H2 database
- Tesseract OCR on `PATH` for scanned-PDF and image OCR

## Run locally

Open two terminals in the project root (`D:\java mini project`).

**Terminal 1 — backend**

```powershell
mvn spring-boot:run
```

The API starts at `http://localhost:8080`. The default H2 database is stored under `./data/`. The H2 console is available at `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:file:./data/paperiq`, username `sa`, blank password). Do not expose the H2 console on a public deployment.

**Terminal 2 — frontend (React web app)**

```powershell
npm install
npm run dev
```

Open `http://localhost:5173`. Vite proxies `/api` requests to the backend.

**Optional: desktop frontend (JavaFX)**

```powershell
cd frontend-javafx
mvn javafx:run
```

This JavaFX application connects to the same Spring Boot backend on `http://localhost:8080` and exposes a desktop dashboard, navigation shell, and REST-connected service layer while preserving the existing backend rules and analysis logic.

To create a production frontend bundle, run `npm run build`; generated files are written to `dist/`. Run backend tests with `mvn test`.

## Use MySQL

Create a database and user in MySQL, then set the backend environment variables before starting Spring Boot:

```powershell
$env:DATABASE_URL = "jdbc:mysql://localhost:3306/paperiq?createDatabaseIfNotExist=true"
$env:DATABASE_USERNAME = "paperiq"
$env:DATABASE_PASSWORD = "replace-with-a-local-password"
$env:DDL_AUTO = "update"
mvn spring-boot:run
```

The MySQL schema reference is in `backend/src/main/resources/db/schema-mysql.sql`. Keep credentials in environment variables or a secret manager; never commit them. For managed production databases, apply reviewed migrations and use `DDL_AUTO=validate` rather than automatic schema updates.

## OCR configuration

Install Tesseract and ensure its executable is on `PATH`; on Windows the application also checks the standard `C:\Program Files\Tesseract-OCR\tesseract.exe` installation location. Alternatively set `TESSERACT_COMMAND` to its executable path. The default command is `tesseract`. Scanned PDFs are rendered page-by-page for OCR only when selectable PDF text is absent. OCR is not bundled, and upload returns an actionable error if the executable is unavailable.

## Supported uploads

| Format | Extraction |
|---|---|
| PDF | PDFBox text extraction; Tesseract OCR fallback for scanned pages |
| DOCX | Apache POI paragraphs and table text |
| PPTX | Apache POI slide text |
| TXT | UTF-8 text |
| PNG, JPG, JPEG | Tesseract OCR |

Uploads are limited to 10 MB. The backend checks filename extension and basic file signatures, then parses the document before returning extracted text. File bytes are not retained; analysis text and classifications are saved. A question paper can also be entered manually.

## Classification

The backend maps common cognitive action verbs to Bloom’s six levels, then computes a 1–10 complexity score from the predicted level, marks (when present), multi-step connectors, and prompt length. Score bands map to Easy, Medium, and Hard. Each question includes its score and rationale; low-confidence/incomplete prompts are flagged for teacher review. The rules live in `RuleBasedQuestionClassifier` and can be extended without exposing any external-model credentials.

Teacher corrections are stored in separate `reviewed_bloom_level` and `reviewed_difficulty` fields. Dashboard counts use the effective (reviewed, when available) labels; each question response retains both the original prediction and review values.

## API overview

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/dashboard` | Database-backed workspace totals, Bloom counts and recent papers |
| `GET` | `/api/analyses?search=...` | Searchable analysis history |
| `GET` | `/api/analyses/{id}` | Saved results and question-level details |
| `POST` | `/api/extract` | Multipart `file` upload and question extraction preview |
| `POST` | `/api/analyses` | Save and classify `{paperName, subject, questions}` |
| `PATCH` | `/api/analyses/{id}/questions/{questionId}` | Save teacher Bloom/difficulty review |
| `GET` | `/api/questions` | Question bank |
| `DELETE` | `/api/analyses/{id}` | Delete an analysis and its questions |
| `GET` | `/api/analyses/{id}/report.pdf` | Download PDF report |
| `GET` | `/api/analyses/{id}/report.xlsx` | Download Excel report |

## Tests and limitations

`mvn test` covers Bloom/difficulty examples, parser behavior, PDF/DOCX/PPTX/TXT extraction, corrupt PDFs, OCR-unavailable messaging, database persistence, calculated dashboard totals, teacher review preservation, report download, and invalid uploads. OCR success depends on a local Tesseract installation and is not assumed by the tests.

The starter project intentionally does not include user accounts, authentication, multi-tenant access control, external AI services, subject-management CRUD, or remote file storage. Do not deploy the API publicly without adding authentication/authorization, rate limits, HTTPS, and production database operations. There are no seeded/demo statistics; an empty database displays zero real analyses.
