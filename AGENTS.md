# AGENTS.md

Conventions for humans and coding agents working on this repository.

See [README.md](README.md) for requirements, building and running the application, code formatting,
and database migrations.

## Code style

* Write idiomatic code that humans can read and review.
* Aim to keep the codebase lean, consistent, and composable, but avoid premature abstractions.
* Changes should fit into the codebase as if they had always been there: match existing patterns,
  adjust code the change touches or makes inconsistent.

### Naming and variable declarations

* Name domain concepts in Finnish without diacritics (e.g. `Yksilo`, `Osaaminen`,
  `Tyomahdollisuus`), and technical parts in English (e.g. `YksiloService`, `findById`).
* Prefer local type inference (`var`) over explicit types where the type is clear from the context
  (e.g. already present on the right-hand side of the assignment).
* Avoid unnecessary intermediate variables, unless they improve readability.
  * For example, instead of `var methodResult = someMethod(); return methodResult;`, simply
    use `return someMethod();`.
* Do not repeat information that is already present in the context (e.g. enclosing class name or
  method argument types).

### Code comments

Default to no comment. Add one where a reader who understands the surrounding code would still be
stuck:

* **Why:** an external constraint, an API quirk, a deliberate trade-off.
* **How it works,** when names alone can't carry it: math, a non-obvious algorithm, an invariant.
  State the idea and define the notation once, then let names and short trailing comments refer to
  it.

When writing comments:

* Prefer one line, two at most, but take what a reader needs to follow the code; readability beats
  brevity.
* Don't justify a change; comments describe the code as it is, not how it got that way. An external
  bug or limitation that still applies is worth a line.
* Javadoc: a couple of lines at most, what it does. No rationale paragraphs.
* In tests, one line naming the scenario is fine when the setup does not show it.

## Writing tests

* Test behavior, not implementation. A test checks what the code must achieve. If a harmless
  refactor would break it, it is testing implementation.
* Derive expected values from the requirement and the inputs, never from running the code and
  copying its output.
* Assert only what the requirement cares about, and make expectations readable: name the fields that
  matter instead of relying on argument order or placeholder values.
* Set up state through the system's existing abstractions. Reach into internals only when nothing
  else can produce the desired state.
* Do not test the same rule twice. Test it once, at the level where the behavior can actually be
  observed.
* Name tests by the outcome they verify, and group related tests structurally rather than with name
  prefixes.
* When reviewing tests, look for these problems explicitly, including redundant tests.

## Commit messages

* Start with the Jira issue and a capitalized summary: `OPHJOD-1234: Add new endpoint`.
* Keep messages short and to the point, in the style of existing commits.
* The subject line should be a short summary less than 60 characters. Use the body for significant
  details, if necessary.
* Do not add any `Co-Authored-By` trailers.
