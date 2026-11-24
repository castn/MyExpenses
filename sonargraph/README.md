# Sonargraph

Architecture and quality analysis with [Sonargraph](https://www.hello2morrow.com/products/sonargraph) (hello2morrow)
through its Gradle plugin `com.hello2morrow.sonargraph`. Sonargraph reads the compiled `.class` files of each module
and its source folders; Kotlin is analysed as part of the Java model.

- `MyExpenses.sonargraph/` – the Sonargraph system, open it in Sonargraph-Architect to add architecture files and checks
- `sonargraph.gradle` – plugin settings and the tasks below, applied from the root `build.gradle`

## Tasks

| Task | What it does |
| --- | --- |
| `sonargraphUpdateModules` | compiles all modules and writes them into `MyExpenses.sonargraph/system.sonargraph`; everything else in the file stays |
| `sonargraphCompile` | compiles what Sonargraph analyses: Android modules in the first variant of `internDebug`, `debug`, JVM modules `main` |
| `sonargraphReport` | report for the system into `build/sonargraph/`, needs a license (see below) |

Run `sonargraphUpdateModules` after adding or removing a module. Before a report, compile first:

```
./gradlew sonargraphCompile sonargraphReport
```

## Why an own module task

The plugin's `sonargraphCreateOrUpdateSystem` only knows Gradle `sourceSets`, so Android modules end up empty, and
every run overwrites the whole system file. It is disabled here. `sonargraphUpdateModules` takes the class folders of
AGP 9 with built-in Kotlin (`build/intermediates/built_in_kotlinc/<variant>/…` and `javac/<variant>/…`) instead.

## License

`sonargraphReport` needs Sonargraph-Build with a license, never committed. Set one of these as Gradle property
(`~/.gradle/gradle.properties`) or as environment variable, the Gradle property wins:

- `SONARGRAPH_LICENSE_FILE` – path to the license file
- `SONARGRAPH_ACTIVATION_CODE` – activation code

Sonargraph-Build itself is downloaded by the plugin to `~/.hello2morrow` on first use.

## Configuration cache

The plugin's tasks read `Task.project` at execution time, so they are marked as not compatible; Gradle then runs
them without the configuration cache.
