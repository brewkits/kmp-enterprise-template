# Contributing

## Before you open a pull request

```bash
brew install lefthook && ./scripts/setup-hooks.sh   # once
./scripts/check.sh                                  # formatting, analysis, tests
```

- Branch from `main`. Commit messages follow `type(scope): description`
  (`feat|fix|chore|docs|test|perf|refactor|ci|style|revert`).
- A bug fix comes with a test that fails without it.
- New UI strings go in every language (`values`, `values-vi`, `values-ja`).
- A changed public API of an `:api` module needs `./gradlew apiDump`; a changed dependency
  needs `./gradlew :composeApp:dependencyGuardBaseline`.
- Do not upgrade AGP past 8.x; the build refuses it.
- Do not commit secrets, `google-services.json`, signing files or personal paths.

CI must be green. The GitHub Actions workflows show the required checks and their configuration.

Contributions are accepted under the [Apache-2.0 license](LICENSE).
