# Java container memory: heap, off-heap and the OOM Killer

Source code for the article **Your Java Container Has 1 GB of Memory. How Much Should Go to the Heap?**

- English (ITNEXT): [ITNEXT LINK]
- Portuguese (LinkedIn): [LINKEDIN LINK]

Five small, dependency-free programs that show why `-Xmx` caps only the heap, and what happens when everything else in the JVM hits the container limit.

| Program | What it shows | Article |
|---|---|---|
| `Shop.java` | About 5 GB of short-lived objects passing through a 64 MB heap | Section 1 |
| `LeakyShop.java` | Heap exhaustion: Full GCs that free nothing, then `OutOfMemoryError` | Section 2 |
| `Neighbours.java` | Direct buffers breaching the container limit: exit code 137, no Java error | Section 3 |
| `LiveNeighbours.java` | A live process to inspect with Native Memory Tracking (NMT) | Section 4 |
| `MeasureGC.java` | Time spent in GC pauses for a given live set and allocation rate | Steps 2 and 3 |

## Requirements

- JDK 21 or later
- Podman or Docker on Linux, for the container tests (with Docker, replace `podman` with `docker`)

## Build

```bash
javac --release 21 *.java
```

`--release 21` matters if your local JDK is newer: the container tests run on Java 21, which rejects classes compiled for a later version with `UnsupportedClassVersionError`.

## 1. Allocation rate vs live objects

```bash
java -Xmx64m -XX:+UseG1GC -Xlog:gc Shop
```

Look for lines such as `38M->1M(64M)`: 38 MB in use before the collection, 1 MB after it.

## 2. Failure inside the JVM: heap exhaustion

```bash
java -Xmx64m -XX:+UseG1GC -Xlog:gc LeakyShop
```

Look for `Pause Full` with `63M->63M(64M)`, followed by `java.lang.OutOfMemoryError`.

## 3. Failure outside the JVM: the OOM Killer

```bash
podman run --name neighbours -m 256m --memory-swap 256m \
  -v "$PWD":/app:Z -w /app \
  docker.io/library/eclipse-temurin:21 \
  java -Xmx64m -XX:MaxDirectMemorySize=512m Neighbours
echo $?
```

Expected output:

```
50 MB off-heap
100 MB off-heap
150 MB off-heap
200 MB off-heap
137
```

Confirm the cause, then remove the container:

```bash
podman inspect neighbours --format '{{.State.OOMKilled}}'
podman rm neighbours
```

## 4. Auditing memory with NMT

```bash
java -XX:+UseG1GC -Xmx64m -XX:MaxDirectMemorySize=512m \
  -XX:NativeMemoryTracking=summary LiveNeighbours &
```

Once it prints `200 MB off-heap. Waiting...`:

```bash
jcmd $! VM.native_memory summary scale=MB
grep VmRSS /proc/$!/status   # Linux only
kill $!
```

Compare `committed` with the 64 MB set in `-Xmx`. The direct buffers appear under `Other`.

To see how much the collector itself costs, repeat the test with `-XX:+UseSerialGC` and then `-XX:+UseG1GC`, and compare the `GC` line. Use `scale=KB` here: with SerialGC that line is under 1 MB, so it can disappear from the output with `scale=MB`.

## 5. Which collector did the JVM pick?

```bash
podman run --rm -m 1g docker.io/library/eclipse-temurin:21 \
  java -XX:+PrintFlagsFinal --version | grep -E 'Use(Serial|G1)GC | MaxHeapSize '
```

Up to JDK 26, a JVM that sees less than 1792 MB of memory, or a single CPU, picks SerialGC instead of G1GC. `MaxHeapSize` also shows the default heap: 25% of the limit, or 256 MB in a 1 GB container.

## 6. How GC cost grows as the live set approaches the heap size

```bash
podman run --rm --cpus 2 -m 1g --memory-swap 1g \
  -v "$PWD":/app:Z -w /app \
  docker.io/library/eclipse-temurin:21 \
  java -XX:+UseG1GC -Xmx600m MeasureGC 350 200 10
```

The arguments are the live set in MB, the allocation rate in MB/s and the duration in seconds. The program prints one line:

```
live=<MB>MB allocated=<rate>MB/s GC pauses=<percentage>% of the time
```

To explore the ratios discussed in the article, keep `-Xmx600m` and vary the live set, the allocation rate (50 to 500 MB/s) and the collector (`-XX:+UseSerialGC` or `-XX:+UseG1GC`):

| Live set | Heap / live set |
|---|---|
| 150 MB | 4× |
| 350 MB | 1.7× |
| 500 MB | 1.2× |
| 545 MB | 1.1× |

`MeasureGC` is a synthetic test with limits worth knowing:

- It keeps an array of 1 KB objects alive and replaces a random one with every tenth allocation. Real services behave differently.
- It counts GC pauses only. G1's concurrent work also uses CPU and is not included.
- If the reported allocation rate is well below the one you asked for, the JVM could not keep up.

Use it to see the trend, not to size a production service. For that, measure your own process as described in the article.

## Test environment

The figures in the article come from OpenJDK 25.0.5.1 (Red Hat) for the local tests and Eclipse Temurin 21 on Podman for the container tests. Exact numbers vary with the JVM version, collector, CPU count and operating system.
