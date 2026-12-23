# Testing

- JUnit 6 with Hamcrest: use `assertThat(actual, matcher)`, not `assertEquals` or `assertTrue`; `assertThrows` is fine for exceptions.
- Mock with Mockito.
- Name tests with `@DisplayName`.
- Keep `schemacrawler-testdb` and `schemacrawler-test-utility` in `test` scope.

## Test Database

`schemacrawler-testdb` provides an in-memory HSQLDB BOOKS schema. Inject a `Connection` or `DatabaseConnectionSource` with `@WithTestDatabase`.
