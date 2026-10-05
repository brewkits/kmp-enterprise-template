/*
 * Entry header for the bundled SQLCipher. The rename header must come first so every SQLite/SQLCipher
 * symbol resolves to its kmpsc_-prefixed copy and can never bind to the system libsqlite3.
 */
#ifndef KMP_SQLCIPHER_H
#define KMP_SQLCIPHER_H
#include "kmp_sqlcipher_rename.h"
#include "sqlite3.h"
#endif
