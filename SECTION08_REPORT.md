# Section 08 — Regression Test and Modularization

## Extracted classes

- `InteractionRouter`: INPUT/ASK dispatch and mentioned-role targeting.
- `CalendarQueryService`: deterministic `CalendarQuery` planning and event reads.
- `NotesQueryService`: structured note query and metadata-candidate ranking.
- `FinanceQueryService`: wallet/category/date scope and DAO aggregation request.
- `RagOrchestrator`: retrieval state, candidate diagnostics, deterministic fallback, and grounded prompt.
- `AiGateway`: provider request construction, retry delegation, and `AiError` result mapping.

`ChatViewModel` continues to own UI state, messages, pending dialogs, and `viewModelScope`.

## Removed duplicate planning from callers

- INPUT/ASK `when` dispatch moved to `InteractionRouter`.
- Calendar date-range planning moved out of the event ViewModel helper.
- Finance wallet/category/date query construction moved out of the finance ViewModel helper.
- Notes database querying and candidate ranking moved to `NotesQueryService`.
- Main RAG state/prompt planning moved out of `ChatViewModel`.
- OpenAI request/retry handling moved out of `ChatViewModel` into `AiGateway`/`OpenAiClient`.

## Tests

The cumulative suite covers Sections 01–07 plus `RegressionMatrixTest` for routing, cross-role identity, scopes, fixed Jakarta time boundaries, and explicit-wallet precedence.

Command intended for a standard Android checkout:

```bash
./gradlew testDebugUnitTest
```

The supplied archive had no Gradle Wrapper, no system Gradle runtime was available, and outbound DNS was unavailable. A standard wrapper JAR therefore could not be generated/downloaded in this environment. Static regression contracts and ZIP integrity are validated locally; Gradle execution remains blocked until a standard wrapper is generated in a networked environment.

## Build hygiene

- No dependency added.
- Release minification remains disabled because a release smoke test could not run.
- Cloud backup and device transfer exclude databases, shared preferences, and root app files containing local personal data or tokens.
