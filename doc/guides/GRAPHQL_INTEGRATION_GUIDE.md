# GraphQL Integration Guide (Apollo KMP)

Inspired by **Confetti (John O'Reilly)**, this guide outlines how to introduce GraphQL to this KMP Base Project without breaking the existing REST (Ktor) architecture.

## Strategy: The Adapter Pattern
1. Create a new module: `:core:graphql`.
2. Add `com.apollographql.apollo3:apollo-runtime` to the module.
3. Expose a `GraphQLDataSource` that executes `.query()` and maps the Apollo models to our standard `DataResult<T>`.
4. Inject `GraphQLDataSource` alongside `BaseRemoteDataSource` into your Repositories.

This ensures our `Orbit MVI` ViewModels remain completely ignorant of whether the data came from REST or GraphQL.
