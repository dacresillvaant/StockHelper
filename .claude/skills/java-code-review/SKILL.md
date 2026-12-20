---
name: java-code-review
description: Reviews Java code for bugs, naming issues, code smells, Java 17 idioms and the house conventions in CLAUDE.md. Use only when user directly asks to use this skill.
argument-hint: "[file path | commit hash | (empty = uncommitted changes)]"
allowed-tools: Read, Grep, Glob, Bash(git diff:*), Bash(git show:*), Bash(git status:*)
disable-model-invocation: true
---

Review Java code. Follow these steps:

## Step 0 — What to review
Decide from the arguments: `$ARGUMENTS`
- **Empty:** review uncommitted changes, `git diff HEAD` plus untracked `.java` files from `git status --porcelain`. If there are none, ask what to review.
- **Commit hash:** review that commit with `git show <hash>`.
- **File path:** review the whole file.
- **Code pasted in the message:** review the pasted code.

For a commit or uncommitted changes, read the changed `.java` files in full for context.

## Step 1 — Java version
This project is Java 17 (Spring Boot 3.4.3). Don't suggest language or API features above Java 17.

## Step 2 — Review for bugs and correctness
- **Null safety:** flag unguarded dereferences; suggest `Optional<T>` for values that may be absent
- **Resource leaks:** flag unclosed `InputStream`, `Connection`, `PreparedStatement`; suggest try-with-resources
- **equals/hashCode:** if one is overridden without the other, flag it
- **Collection mutation:** flag modification of a collection while iterating over it
- **Thread safety:** flag shared mutable fields accessed from multiple threads without synchronization
- **Off-by-one:** review loop bounds and index access

## Step 3 — Review naming and style
- Classes/interfaces: must be `PascalCase`
- Methods/variables: must be `camelCase`
- Constants (static final): must be `SCREAMING_SNAKE_CASE`
- Flag single-letter variable names outside of loop counters (`i`, `j`, `k`)
- Don't flag wildcard imports

## Step 4 — Review Java idioms
- Suggest streams/lambdas over verbose imperative loops where clarity improves
- Suggest try-with-resources for `Closeable` resources
- Suggest sealed classes for fixed hierarchies; pattern matching for `instanceof` chains

## Step 5 — Review code smells
- Methods longer than 20 lines: suggest extracting to named helper methods
- Classes with more than one clear responsibility: suggest splitting
- Magic numbers/strings: suggest named constants
- Deep nesting (more than 3 levels): suggest early returns or extraction

## Step 6 — House conventions
Check every rule under "House coding conventions" in the project's `CLAUDE.md` and flag each violation, naming the rule.

## Output format
Respond with:
1. **Summary** — 1–2 sentences overall assessment
2. **Issues** — grouped by severity:
   - 🔴 **Critical** (bugs, resource leaks, thread safety)
   - 🟡 **Warning** (naming, missing equals/hashCode, raw types)
   - 🔵 **Suggestion** (idiom improvements)

   Number every issue with one running number across all severities (1, 2, 3, … continuing from Critical through Warning to Suggestion), written at the start of the issue, so it can be referred to as "issue 4". Never restart numbering per severity group.
3. **Strengths** — what is done well (at least one observation)

Be concise. Each issue: one sentence description + one-line fix example.
