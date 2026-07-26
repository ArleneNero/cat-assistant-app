# Test command

Run the complete local regression suite with:

```bash
./gradlew testDebugUnitTest
```

## Environment note

The source archive did not contain a Gradle Wrapper. The project uses Android Gradle Plugin 9.1.1. During this implementation the standard wrapper JAR could not be generated or downloaded because no Gradle runtime was installed and outbound DNS was unavailable. Do not commit a fabricated wrapper JAR. Generate the standard wrapper in a networked development environment with the Gradle version required by AGP 9.1.1, then run the command above.

## Regression coverage

- ASK read-only and INPUT confirmation
- Cross-role request identity
- Current/all room and wallet/folder/tag/calendar/project scopes
- Fixed Asia/Jakarta calendar ranges and all-day/overnight events
- Notes metadata, ambiguity, archive/trash, and RAG lifecycle
- Finance income, expense, transfer, auto-save, edit/delete, and idempotency
- RAG Ready/NoData/NoRelevantContext/Failed and lexical-only behavior
- Command preview, confirm, cancel, stale target, and duplicate request
- AI 401/429/network/503/invalid-response classification

No new runtime or test dependency was added for Section 08.
