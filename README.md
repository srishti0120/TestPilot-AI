# TestPilot AI — Autonomous Software Testing and Quality Intelligence Platform

TestPilot AI is a full-stack Java engineering platform that analyzes Java Maven projects via ASTs, generates JUnit 5 test suites (rule-based and AI-assisted), executes tests inside isolated non-root Docker sandboxes, analyzes failures, measures JaCoCo coverage and PIT mutation scores, compares regressions across project versions, and generates downloadable HTML and PDF reports.

## Current Phase Status

- **Phase 1: Environment and Foundation** (Complete)
  - Docker Compose PostgreSQL 16 service (`localhost:5433`)
  - `testpilot-sandbox:latest` non-root offline Docker execution image (JDK 21 + Maven + JUnit 5 + Mockito + JaCoCo + PITest)
  - Spring Boot 3.4.3 backend (`auth`, `project`, `security`, `config`, `common`) with Flyway normalized schema (16 tables)
  - JWT authentication, BCrypt password hashing, role-based authorization, and user-level project isolation
  - ZIP upload security validation (ZIP-Slip protection, magic-byte validation, entry/size limits, `pom.xml` validation, single-wrapper normalization)
  - React + Vite + Tailwind CSS dark-mode SaaS shell (Landing, Auth, Dashboard, Projects)

- **Phase 2: Code Analysis** (Complete)
  - JavaParser AST extraction (`analyzer`) supporting Java 21 classes, interfaces, enums, records, constructors, methods, parameters, branches, loops, exception blocks, method calls, and dependencies
  - Cyclomatic complexity, branch counts, and risk factor classification (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`)
  - REST APIs: `POST /api/analysis/versions/{versionId}` and `GET /api/analysis/versions/{versionId}`

- **Phase 3: Test Generation** (Complete)
  - **Rule-Based Strategy**: Boundary values (zero, negative, extreme), null handling, empty strings/collections/arrays, exception scenarios, branch coverage
  - **AI Strategy**: Configurable LLM API (OpenAI-compatible), retry with feedback, automatic fallback to rule-based
  - **Hybrid Strategy**: AI-first with rule-based fallback
  - JavaParser syntax validation of generated tests
  - Docker sandbox compilation verification
  - REST APIs: `POST /api/generation/versions/{versionId}`, `GET /api/generation/versions/{versionId}/suites`, `PUT /api/generation/suites/{suiteId}`, `DELETE /api/generation/suites/{suiteId}`

- **Phase 4: Test Execution** (Complete)
  - Docker sandbox execution with resource limits (CPU, memory, pids, network=none, read-only FS)
  - Asynchronous job management via `ExecutorService` + `CompletableFuture`
  - Live stdout/stderr log streaming via SSE (`/api/executions/stream/{executionId}`)
  - Surefire XML result parsing
  - Execution cancellation
  - REST APIs: `POST /api/executions`, `GET /api/executions/{executionId}`, `GET /api/executions/versions/{versionId}`, `GET /api/executions/{executionId}/results`, `GET /api/executions/{executionId}/logs`, `POST /api/executions/{executionId}/cancel`

- **Phase 5: Quality Analysis** (Placeholder)
  - JaCoCo coverage integration (line, branch, method, class, instruction)
  - PIT mutation testing (killed/survived mutations, mutation score)
  - Failure analysis with AI defect explanations
  - Regression testing across versions

- **Phase 6: Frontend** (Partially Complete)
  - Dashboard with project metrics
  - Project management (upload, versioning, file browsing)
  - Code analysis view with complexity metrics and risk findings
  - Test generation with strategy selection and suite management
  - Real-time execution monitor with live logs and results
  - Remaining pages as placeholders

## Quick Start

### 1. Prerequisites
- Java 21 (JDK)
- Node.js 20+ and npm
- Docker Desktop (with Linux containers)
- PostgreSQL 16 (via Docker Compose)

### 2. Environment Variables
Copy `.env.example` to `.env` and adjust secrets:
```powershell
Copy-Item .env.example .env
```

Key variables:
- `SPRING_DATASOURCE_URL` — PostgreSQL JDBC URL
- `TESTPILOT_JWT_SECRET` — JWT signing secret (override in production)
- `TESTPILOT_LLM_ENABLED` — Enable AI test generation (`true`/`false`)
- `TESTPILOT_LLM_API_KEY` — LLM API key
- `TESTPILOT_DOCKER_IMAGE` — Sandbox image name (`testpilot-sandbox:latest`)

### 3. Start PostgreSQL & Build Sandbox Image
```powershell
docker compose up -d
docker build -t testpilot-sandbox:latest ./docker/sandbox
```

### 4. Run Backend (Java 21)
```powershell
cd backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
.\mvnw.cmd spring-boot:run
```
Backend runs on `http://localhost:8080`

### 5. Run Frontend
```powershell
cd frontend
npm install
npm run dev
```
Frontend runs on `http://localhost:5173`

## Architecture

```
testpilot-ai/
├── backend/                    # Spring Boot 3.4.3 (Java 21)
│   ├── src/main/java/com/testpilot/
│   │   ├── auth/               # JWT authentication
│   │   ├── project/            # Project & version management
│   │   ├── analyzer/           # JavaParser AST analysis
│   │   ├── generator/          # Test generation (Rule/AI/Hybrid)
│   │   ├── execution/          # Docker sandbox execution
│   │   ├── security/           # Spring Security config
│   │   ├── config/             # AppProperties
│   │   └── common/             # Exceptions, responses
│   └── src/main/resources/db/migration/  # Flyway V1-V2
├── frontend/                   # React 18 + Vite + Tailwind
│   ├── src/pages/              # Dashboard, Projects, Analysis, Generation, Executions
│   ├── src/layouts/            # DashboardLayout with sidebar
│   └── src/context/            # AuthContext
├── docker/
│   └── sandbox/                # Dockerfile for execution sandbox
├── sample-projects/            # Test Maven projects with intentional bugs
│   ├── calculator/             # Math operations with divide-by-zero bug
│   ├── banking/                # Account/transfer with atomicity bugs
│   ├── grading/                # Student/course with GPA weighting bugs
│   ├── stringutils/            # String manipulation with edge-case bugs
│   └── inventory/              # Product/stock with reservation bugs
└── docker-compose.yml          # PostgreSQL service
```

## Technology Stack

| Layer | Technology |
|-------|------------|
| Language | Java 21, JavaScript (ES2024) |
| Backend | Spring Boot 3.4.3, Spring Security, Spring Data JPA, Hibernate |
| Database | PostgreSQL 16, Flyway migrations |
| AST Parsing | JavaParser 3.26.2 |
| Testing | JUnit 5, Mockito, JaCoCo, PITest |
| Build | Maven 3.9.9 |
| Frontend | React 18, Vite, Tailwind CSS, Recharts, Lucide React, Axios |
| Container | Docker, non-root sandbox (UID 10001) |
| Auth | JWT (JJWT 0.12.6), BCrypt (strength 12) |

## API Endpoints

### Authentication
- `POST /api/auth/register` — Register new user
- `POST /api/auth/login` — Login, returns JWT
- `GET /api/auth/me` — Current user profile

### Projects
- `POST /api/projects` — Upload new project (multipart)
- `POST /api/projects/{projectId}/versions` — Upload new version
- `GET /api/projects` — List user's projects
- `GET /api/projects/{projectId}` — Get project with versions
- `GET /api/projects/versions/{versionId}/files` — List source files
- `DELETE /api/projects/{projectId}` — Delete project

### Analysis
- `POST /api/analysis/versions/{versionId}` — Run AST analysis
- `GET /api/analysis/versions/{versionId}` — Get analysis results

### Test Generation
- `POST /api/generation/versions/{versionId}` — Generate tests (mode: `HYBRID`, `RULE_BASED`, `AI`)
- `GET /api/generation/versions/{versionId}/suites` — List generated suites
- `PUT /api/generation/suites/{suiteId}` — Update test suite code
- `DELETE /api/generation/suites/{suiteId}` — Delete suite

### Execution
- `POST /api/executions` — Start test execution
- `GET /api/executions/stream/{executionId}` — SSE stream (progress + logs)
- `GET /api/executions/{executionId}` — Get execution status
- `GET /api/executions/versions/{versionId}` — List executions for version
- `GET /api/executions/{executionId}/results` — Get test results
- `GET /api/executions/{executionId}/logs` — Get execution logs (supports `afterSeqNo`)
- `POST /api/executions/{executionId}/cancel` — Cancel running execution

## Sample Projects

Five Maven projects with intentional bugs for testing:

| Project | Description | Key Bugs |
|---------|-------------|----------|
| `calculator.zip` | Math operations | Divide by zero returns 0, modulo negative, factorial overflow |
| `banking.zip` | Account/transfer | Non-atomic transfer, frozen target not checked, fee overdraft |
| `grading.zip` | Student/course | GPA not credit-weighted, ranking ties, std dev population vs sample |
| `stringutils.zip` | String manipulation | Overlapping counts, emoji surrogate pairs, truncation length |
| `inventory.zip` | Product/stock | Overstock silent cap, reflection field access, inactive in value |

Upload any zip via **Projects** page → **Analyze** → **Generate Tests** → **Execute**.

## Security Controls

- **ZIP-Slip Protection**: Canonical path resolution with `startsWith()` check
- **Upload Limits**: 50MB upload, 200MB uncompressed, 5000 entries max
- **Magic Bytes**: Validates `PK` header
- **Sandbox Isolation**: Non-root UID 10001, `--network=none`, `--read-only`, `--cap-drop=ALL`, `--security-opt=no-new-privileges`, CPU/memory/pids limits
- **User Isolation**: All queries scoped by `user_id` foreign key
- **No Code Execution in Backend**: All untrusted code runs in sandbox containers only

## Testing

```powershell
cd backend
.\mvnw.cmd test
```

Expected: 15 tests passing (Auth, Project, Analysis, ZIP security, AST analyzer)

## Known Limitations

1. **AI Generation**: Requires valid `TESTPILOT_LLM_API_KEY` and `TESTPILOT_LLM_ENABLED=true`
2. **Coverage/Mutation**: Phase 5 placeholders — JaCoCo and PIT not yet wired to execution results
3. **Regression**: Cross-version AST diffing not implemented
4. **Reports**: PDF/HTML generation not implemented
5. **Windows Paths**: Sandbox uses Linux paths; volume mounting handles conversion
6. **Single-Node**: No distributed execution queue; uses in-memory `ExecutorService`

## Future Enhancements

- WebSocket-based real-time execution updates
- Distributed execution queue (Redis + multiple workers)
- Git integration for automatic version analysis
- Custom rule DSL for test generation
- Mutation testing result visualization
- Multi-language support (Python, JavaScript, Go)

## License

MIT License — Built for portfolio demonstration and technical interviews.