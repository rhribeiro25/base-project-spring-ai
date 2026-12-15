# Build and testing

## Complete verification

Use JDK 25 when running Gradle on the host:

```bash
./gradlew clean build
```

This command validates and generates the OpenAPI contract, compiles the application, executes the
test suite, verifies architectural rules, and creates the executable JAR.

## Focused commands

```bash
./gradlew test
./gradlew openApiValidate
./gradlew openApiGenerate
./gradlew test --tests '*ChatControllerTest'
```

## Test scope

The suite covers:

- domain invariants and the application use case;
- HTTP validation, successful responses, and errors;
- OpenAPI generation and generated contract usage;
- static contract availability and Swagger UI configuration;
- system and user prompt rendering;
- untrusted context and question boundaries;
- structured model-output conversion and domain invariants;
- malformed structured output translation to a safe `502` response;
- deterministic arithmetic and date tool behavior, including rejected inputs;
- the complete fake-Ollama tool-call loop and endpoint tool isolation;
- hexagonal dependency rules with ArchUnit;
- Spring AI integration against a test HTTP server that simulates Ollama.

The standard suite does not require Docker, a GPU, or an installed model. It validates contract,
transport, mapping, and prompt composition, but it does not evaluate the quality of a real model's
answers.

The HTML test report is generated at `build/reports/tests/test/index.html`.
