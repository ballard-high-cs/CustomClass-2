# CustomClass expanded assignment — Java autograder

Runs entirely in **Java 17+** using the standard JDK. No Python, Maven, JUnit, GitHub API, or local web server.

## Setup and run

1. Extract this ZIP.
2. Edit `usernames.csv`, using `FirstName,Username` (the header is optional). Students must have a **public** repository named `CustomClass`.
3. From the extracted folder, run:

```bat
javac CustomClassGrader.java
java CustomClassGrader
```

To grade only one student:

```bat
java CustomClassGrader --user studentgithubname
```

To use a different roster:

```bat
java CustomClassGrader --csv myroster.csv
```

To test locally without GitHub, use `--local folder` where `folder/studentgithubname` contains that student's Java files. `--local` is useful for testing but bypasses the remote repository verification.

## Outputs

- `index.html`: compact expandable score-card grid; each card displays **GitHub username, base class name, second class name, and score**.
- `results.csv` and `results.tsv`: one row per student, including class names and check results.
- `latest-version/<username>/`: downloaded Java sources.
- `grader-build/<username>/`: compiled class files, separated by student.

**Students are sorted by GitHub username (case-insensitive) before grading**, and reports preserve this order. The repository is always `CustomClass` (no `--repo` option).

## Grading checks

Fifteen automated points, as listed in `ASSIGNMENT.md`.

The grader uses the standard Java compiler's syntax tree (`com.sun.source.tree`) to inspect each Java file. It selects the base class by looking for a class with a private field typed as another submitted class; constructor checks are based on declared argument types, and reference assignment checks detect direct assignments like `this.teamCaptain = teamCaptain` or `teamCaptain = captain` inside the constructor.

### Known limitations

- Assumes two student model **top-level classes**, plus a `<BaseClass>Tester` class, with a clear composition relationship; complex projects with many classes, inheritance or packages might need teacher review.
- An all-argument constructor is checked for a matching set of parameter **types**, one for each non-static field. This does not prove that it assigns every field correctly; review constructor semantics manually.
- A partial constructor must use a nonempty proper subset of instance-variable parameter types and include the second-class type.
- Direct reference assignments are recognized; delegating via `this(...)`, setters, helper methods, or other indirect initialization may need manual review.
- The tester is scanned for `new` constructor calls and `System.out.print/println(objectVariable)`. It is not executed. The grader checks `toString()` signatures with a return expression but cannot assess the *quality* of the text; review the actual output manually.
- GitHub HTML tree discovery may change; this tool does not use the GitHub API. Files in the repository root or common `src/`, `src/main/java/`, `java/`, `submission/` locations are the most reliable.
- For a rerun, existing compiled files in the student's build folder may remain, but the compiler compiles all of the current student's downloaded `.java` sources together. For a completely fresh run, delete `grader-build` and `latest-version` first.

## Requirements

Windows / macOS / Linux, with `javac` and `java` from a **JDK 17 or newer** available on PATH. Internet access is required for GitHub mode.
