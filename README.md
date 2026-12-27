# TestPilot – AI-Powered Java Testing Agent

TestPilot takes a GitHub repository URL and automatically writes unit tests for it.
It clones the repo, finds the Java classes, uses an LLM to plan and generate
**JUnit 5 + Mockito** tests, runs them, repairs the ones that fail, measures
coverage with **JaCoCo**, and opens a **Pull Request** with the new tests.

## How it works

```
clone → analyze → for each class: plan → generate → run → repair (if failing)
      → measure coverage (JaCoCo) → create branch → commit → push → open PR
```

1. **Clone:** clones the target repository and locates the real Maven project root (`pom.xml`).
2. **Analyze:** scans the Java source files and splits large classes into chunks for the LLM.
3. **Plan and generate:** asks OpenAI to plan test cases per class, then generates a JUnit 5 + Mockito test class.
4. **Run and repair:** runs `mvn test`. If a test fails to compile or fails an assertion, the error is sent back to the LLM to fix (up to 3 repair attempts by default).
5. **Coverage:** runs the JaCoCo Maven plugin and reads the coverage report.
6. **Pull Request:** creates a new branch, commits the passing tests, pushes it and opens a PR through the GitHub API.

A simple web UI shows live progress (which class is being processed, phase and results).

## Tech stack

- **Java 21**, **Spring Boot 3.3** (Web, Thymeleaf)
- **OpenAI API** (default model `gpt-4o-mini`) for test planning, generation and repair
- **JUnit 5**, **Mockito**, **JaCoCo**
- **Git** + **GitHub REST API** for branches and Pull Requests
- Unit tests for every service (`src/test/java`)

## Project structure

```
src/main/java/com/example/testpilot/
├── controller/   REST API + UI (start a run, poll status, get results)
├── service/      Pipeline steps: RepositoryService, CodeAnalyzerService, ChunkingService,
│                 TestPilotAgent, TestGeneratorService, TestRunnerService,
│                 CoverageService, GitService, GitHubService, TestPilotPipelineService
├── model/        AnalysisResult, TestPlan, TestResult, PipelineStatus, JavaFile
├── config/       OpenAI configuration
└── exception/    Custom exceptions
```

## API

| Method | Endpoint                 | Description                               |
|--------|--------------------------|-------------------------------------------|
| POST   | `/api/testpilot/start`   | Start a run for a repository URL          |
| GET    | `/api/testpilot/status`  | Current phase and progress                |
| GET    | `/api/testpilot/result`  | Generated tests, pass/fail and coverage   |

## Run locally

**Requirements:** Java 21, Maven, Git, an OpenAI API key, and a GitHub personal access token (`repo` scope) if you want PRs created.

```bash
export OPENAI_API_KEY=your_openai_key
export GITHUB_TOKEN=your_github_token   # optional, for opening PRs
mvn spring-boot:run
```

Open http://localhost:8080, paste a public Java/Maven repository URL and start the run.

Configurable in `application.properties`: `openai.model`, `testpilot.base-branch`,
`testpilot.max-repair-attempts`, and timeouts for cloning, tests and coverage.

## Author

**N Chaithra** · [LinkedIn](https://linkedin.com/in/nchaithra03) · [GitHub](https://github.com/NChaithra09)
