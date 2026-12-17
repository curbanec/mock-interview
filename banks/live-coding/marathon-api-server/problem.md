# Marathon API Server
Mode: live-coding
Source: HackerRank REST API question "Fastest Runner" (practiced locally in ~/Downloads/marathon-practice), turned around: build the API instead of calling it

## Part 1
Ground rules for the whole exercise: we're looking for good code and good software design, and it's up to you to decide what that means. Your code should be readable and maintainable. Include unit tests for normal operation and edge cases; 100% coverage isn't needed. The service will serve many clients at the same time. Use standard Java 21 and Maven; Gson is already on the classpath for JSON.

The HackerRank "Fastest Runner" question calls a marathon results API. Now your team owns that API, and you're going to build it. The data is given to you: `racedata.RunnerData.load()` returns all 488 runners as `racedata.Runner` records, in the order the API lists them.

Build `GET /api/marathon` on port 8089, using the JDK's built-in HTTP server, `com.sun.net.httpserver.HttpServer`. Every query parameter except `page` is an exact-match filter on the runner field with that name, compared as text: `sex=female`, `age=34` and `country=Kenya` all work, and a runner is returned only if it matches every filter. Results come 10 per page, pages are numbered from 1, and `page` defaults to 1. A page past the end returns an empty `data` array. The response is a JSON object with `page`, `per_page`, `total` (how many runners match), `total_pages`, and `data`, the runners on that page. The runner field names in the API are `name`, `sex`, `id`, `age`, `top_speed`, `bottom_speed`, `average_speed`, `avgheartbeat`, `distance_run`, `marathon_name`, `country`, `number_of_participants`, `personal_best_time`, `stops_taken` and `position`.

Example: `GET /api/marathon?marathon_name=Cityscape%20Marathon&sex=female&page=9` returns `page` 9, `per_page` 10, `total` 81 and `total_pages` 9, and `data` holds a single runner, Gretchen Cummings.

## Part 2
Clients download every page just to sort the results themselves. Add a `sort` parameter: a comma-separated list of fields, each optionally prefixed with a minus sign for descending, such as `sort=finish_time,name` or `sort=-age`. Any runner field can be sorted on, plus a new computed field, `finish_time`: `distance_run / average_speed` in hours, rounded to 2 decimal places. `finish_time` also appears on every runner in the response, and it works as a filter.

Runners with equal sort keys must come back in a consistent order, so a client paging through sorted results never sees a runner twice or misses one. A request the API can't serve, such as an unknown field in a filter or in `sort`, or a bad `page`, gets HTTP 400 with a JSON body that says what's wrong.

Example: `?marathon_name=Cityscape%20Marathon&sex=female&sort=finish_time,name` starts with Gretchen Cummings at 2.76, then Felix Berg and Uma Berg, both at 3.11. The HackerRank question is now a single request.

## Part 3
Race day. The timing system will now send each finisher to the API as they cross the line, hundreds a minute, while thousands of clients read results. Add `POST /api/marathon`: the body is one runner as JSON, without an `id`. The API assigns the id and returns the stored runner.

Clients that page through sorted results while finishers are arriving report seeing the same runner on two pages, and missing others. Change paging so that a client paging through a query never sees a runner twice, and never misses one that was already there when it fetched its first page. Clients that use `page` today must keep working. The service must stay correct while reads and writes happen at the same time.

## Starter code / visible tests

Copied into the session when it's created. `pom.xml` replaces the default session pom, adding Gson.

### pom.xml

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <groupId>interview</groupId>
    <artifactId>marathon-api-server</artifactId>
    <version>1.0-SNAPSHOT</version>

    <properties>
        <maven.compiler.release>21</maven.compiler.release>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    </properties>

    <dependencies>
        <dependency>
            <groupId>com.google.code.gson</groupId>
            <artifactId>gson</artifactId>
            <version>2.13.2</version>
        </dependency>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <version>5.13.4</version>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <version>3.14.1</version>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.5.4</version>
            </plugin>
            <plugin>
                <groupId>org.codehaus.mojo</groupId>
                <artifactId>exec-maven-plugin</artifactId>
                <version>3.1.0</version>
            </plugin>
        </plugins>
    </build>
</project>
```

### src/main/java/racedata/Runner.java

```java
package racedata;

/**
 * One runner's result in one marathon, as the timing system records it.
 * Speeds are in km/h, distance in km, personal best in seconds.
 * Given to you: change it if your design needs to.
 */
public record Runner(
        String name,
        String sex,
        String id,
        int age,
        double topSpeed,
        double bottomSpeed,
        double averageSpeed,
        int avgHeartbeat,
        double distanceRun,
        String marathonName,
        String country,
        int numberOfParticipants,
        int personalBestTime,
        int stopsTaken,
        int position) {
}
```

### src/main/java/racedata/RunnerData.java

```java
package racedata;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The results your service serves: 488 runners across three marathons, always the same.
 * Given to you: you don't need to read how it's generated.
 */
public final class RunnerData {

    private RunnerData() {
    }

    /** Every runner, in the order the existing API lists them. The list is immutable. */
    public static List<Runner> load() {
        return Generator.build();
    }

    private static final class Generator {
        static final String CITY = "Cityscape Marathon";
        static final String SUNSET = "Sunset Serenity Marathon";
        static final String ALPINE = "Alpine Ridge Marathon";
        static final int GENERATED_PER_GROUP = 80;

        final Random rnd = new Random(2026);
        final String[] countries = {"Kenya", "Japan", "Canada", "Brazil", "Norway", "Chile", "India", "Spain",
                "Falkland Islands (Malvinas)", "New Zealand"};

        static List<Runner> build() {
            return new Generator().generate();
        }

        List<Runner> generate() {
            String[] firsts = {"Ava", "Ben", "Cara", "Dev", "Elena", "Finn", "Grace", "Hugo", "Iris", "Jack",
                    "Kira", "Leo", "Mila", "Noah", "Olive", "Paul", "Quinn", "Rosa", "Sam", "Tara",
                    "Uma", "Vince", "Wren", "Xavi", "Yara", "Zack", "Nora", "Owen", "Lena", "Eli",
                    "Ada", "Bruno", "Celia", "Dario", "Esme", "Felix", "Gia", "Hana", "Ivan", "June"};
            String[] lasts = {"Abbott", "Brooks", "Castillo", "Dunn", "Ellis", "Fischer", "Garza", "Hayes",
                    "Ibarra", "Jensen", "Kowalski", "Lam", "Moreno", "Novak", "Okafor", "Petrov", "Quill",
                    "Russo", "Sato", "Tran", "Usman", "Vega", "Walsh", "Young", "Zimmer", "Achebe", "Berg",
                    "Costa", "Dube", "Engel", "Fong", "Holm"};
            Set<String> used = new HashSet<>(List.of("Gretchen Cummings", "Victor Hale", "Marcus Bell",
                    "Liam Adams", "Priya Nair", "Zoe Carter", "Chloe Diaz", "Tomas Reyes"));

            String[] marathons = {CITY, SUNSET, ALPINE};
            String[] sexes = {"female", "male"};

            Map<String, List<Draft>> groups = new LinkedHashMap<>();
            for (String marathon : marathons) {
                for (String sex : sexes) {
                    List<Draft> list = new ArrayList<>();
                    for (int i = 0; i < GENERATED_PER_GROUP; i++) {
                        String name;
                        do {
                            name = firsts[rnd.nextInt(firsts.length)] + " " + lasts[rnd.nextInt(lasts.length)];
                        } while (!used.add(name));
                        double dist = round(20 + rnd.nextDouble() * 22.195, 3);
                        double hours = 3.05 + rnd.nextDouble() * 2.9;
                        double speed = round(dist / hours, 2);
                        list.add(draft(name, sex, marathon, dist, speed));
                    }
                    groups.put(marathon + "|" + sex, list);
                }
            }

            groups.get(CITY + "|female").add(draft("Gretchen Cummings", "female", CITY, 42.195, 15.30));
            groups.get(CITY + "|male").add(3, draft("Victor Hale", "male", CITY, 42.195, 16.88));
            groups.get(SUNSET + "|male").add(2, draft("Marcus Bell", "male", SUNSET, 42.195, 16.01));
            groups.get(SUNSET + "|male").add(57, draft("Liam Adams", "male", SUNSET, 42.195, 15.96));
            groups.get(SUNSET + "|female").add(41, draft("Priya Nair", "female", SUNSET, 42.195, 17.58));
            groups.get(ALPINE + "|female").add(1, draft("Zoe Carter", "female", ALPINE, 42.195, 16.88));
            groups.get(ALPINE + "|female").add(draft("Chloe Diaz", "female", ALPINE, 42.195, 16.88));
            groups.get(ALPINE + "|male").add(0, draft("Tomas Reyes", "male", ALPINE, 42.195, 15.30));

            List<Draft> all = new ArrayList<>();
            for (String marathon : marathons) {
                List<Draft> f = groups.get(marathon + "|female");
                List<Draft> m = groups.get(marathon + "|male");
                for (int i = 0; i < Math.max(f.size(), m.size()); i++) {
                    if (i < f.size()) {
                        all.add(f.get(i));
                    }
                    if (i < m.size()) {
                        all.add(m.get(i));
                    }
                }
            }
            return all.stream().map(d -> d.toRunner(all.size())).toList();
        }

        private Draft draft(String name, String sex, String marathon, double dist, double avgSpeed) {
            String id = new UUID(rnd.nextLong(), rnd.nextLong()).toString();
            int age = 18 + rnd.nextInt(60);
            double topSpeed = round(avgSpeed + 2 + rnd.nextDouble() * 4, 2);
            double bottomSpeed = round(Math.max(1, avgSpeed - 2 - rnd.nextDouble() * 3), 2);
            int heartbeat = 100 + rnd.nextInt(70);
            String country = countries[rnd.nextInt(countries.length)];
            int personalBest = 2000 + rnd.nextInt(3000);
            int stops = rnd.nextInt(8);
            int position = 1 + rnd.nextInt(150);
            return new Draft(name, sex, id, age, topSpeed, bottomSpeed, avgSpeed, heartbeat, dist, marathon,
                    country, personalBest, stops, position);
        }

        private static double round(double v, int places) {
            double f = Math.pow(10, places);
            return Math.round(v * f) / f;
        }

        private record Draft(String name, String sex, String id, int age, double topSpeed, double bottomSpeed,
                             double averageSpeed, int avgHeartbeat, double distanceRun, String marathonName,
                             String country, int personalBestTime, int stopsTaken, int position) {
            Runner toRunner(int participants) {
                return new Runner(name, sex, id, age, topSpeed, bottomSpeed, averageSpeed, avgHeartbeat,
                        distanceRun, marathonName, country, participants, personalBestTime, stopsTaken, position);
            }
        }
    }
}
```

## Interviewer notes (never shown to the candidate)

Context: each part is a ~25-minute live-coding round. This is the provider side of the API he consumed in the HackerRank question. `RunnerData.load()` returns an immutable list of 488 runners, the same seeded data the client exercises use: 3 marathons × 2 sexes, 81–82 each. You can check his server with `curl -g -s 'http://localhost:8089/api/marathon?...'` while it runs. Run his `main` with `mvn -q compile exec:java -Dexec.mainClass=<his main class>`, or ask him to start it. If time is short in Part 1, a tested query service with a thin HTTP adapter still counts as done.

Clarifications to give if asked (stay consistent):
- Part 1: filter values compare as text against the JSON value, the same as the existing API. `average_speed=15.3` matches and `average_speed=15.30` doesn't.
- Part 1: unknown filter field, `page=0`, `page=abc`, or a repeated parameter: his call, but it must be explicit and tested. If he asks what the old API did: unknown fields simply matched nothing.
- Part 1: only GET for now. Other methods: his call (405 is the textbook answer).
- Part 1: `number_of_participants` is opaque data from the timing system. Pass it through, don't recompute it.
- Part 2: rounding is half-up. Numeric fields sort numerically, text fields alphabetically (case-sensitive is fine). A minus sign applies to that key only.
- Part 2: how `finish_time` prints, and what a filter on it matches, is his call, but they must agree. As a Java double, 2.50 prints as `2.5`, so decide whether `finish_time=2.50` matches. Probe this.
- Part 2: an unknown filter field is now a 400, even if Part 1 returned empty results. If he changes Part 1's behavior, ask what that does to existing clients.
- Part 2: report the first error or all of them, his call. `sort=,name` and `sort=-` are bad requests.
- Part 3: POST validation: `name`, `sex` and `marathon_name` are required, and `distance_run` and `average_speed` must be positive. Bad bodies get 400, success gets 201.
- Part 3: a finisher who arrives after a client's first page may or may not show up in that client's later pages. Either is fine, as long as he says which.
- Part 3: scale is about 500 runners today, about 50,000 in a big race. Reads far outnumber writes: thousands of reads a second against a few writes a second. Everything stays in memory, with no database.
- Part 3: new clients may get a new paging mechanism. Old `page` clients must still work. Whether they also become stable is his call.
- Part 3: only if he asks: yes, the timing system retries on timeouts, so the same finisher can arrive twice.

Expected results (fixed data):
- Part 1:
  - `?marathon_name=Cityscape%20Marathon&sex=female&page=9`: total 81, total_pages 9, one runner, Gretchen Cummings. The full record is `{"name":"Gretchen Cummings","sex":"female","id":"34d3d170-b3c7-1f06-2c26-999e75731228","age":67,"top_speed":18.97,"bottom_speed":10.35,"average_speed":15.3,"avgheartbeat":104,"distance_run":42.195,"marathon_name":"Cityscape Marathon","country":"Japan","number_of_participants":488,"personal_best_time":4234,"stops_taken":4,"position":65}`.
  - No filters: total 488, total_pages 49. Page 49 has 8 runners. Page 50 has an empty `data` and still reports total 488.
  - `?country=Falkland%20Islands%20(Malvinas)`: total 41.
  - `?age=77`: total 11.
  - `?average_speed=15.3`: Gretchen Cummings and Tomas Reyes. `?average_speed=15.30`: none.
  - `?country=Kenya&sex=male&marathon_name=Alpine%20Ridge%20Marathon`: total 9.
- Part 2:
  - `?marathon_name=Cityscape%20Marathon&sex=female&sort=finish_time,name`: Gretchen Cummings 2.76, Felix Berg 3.11, Uma Berg 3.11, …
  - `?sort=finish_time`: Priya Nair 2.4 first. Then Chloe Diaz, Victor Hale and Zoe Carter tie at 2.5, in an order set by his tie-break.
  - `?sort=-average_speed`: Priya Nair 17.58, then Chloe Diaz, Victor Hale and Zoe Carter at 16.88. Sorting as text instead puts Felix Novak 9.97 first.
  - `?finish_time=2.76`: Gretchen Cummings and Tomas Reyes.
  - `?sort=-age`: 11 runners are 77, so page 1 is ten of them and page 2 starts with the eleventh.
  - `?sort=height` and `?shoe_size=9`: 400.
- Part 3: POST a runner, then GET with a filter that finds it. Page through a sorted query while POSTing runners that sort before the cursor: no duplicates.

What a strong solution looks like:
- Part 1:
  - Layers: immutable runner data, then a query type parsed and validated from the parameters, then a search service that returns a `Page` record, then a thin HTTP handler (parse, call, write JSON with status, content type and UTF-8 byte length).
  - One field registry, a `Map<String, Function<Runner, Object>>` keyed by API name, drives filtering. In Parts 2 and 3 it also drives sorting and output. No reflection, and no 15-branch switch repeated in three places.
  - Text comparison uses the same formatting the output uses (`String.valueOf` of the value).
  - Query string decoded with `URLDecoder`, so `+` becomes a space.
  - `total_pages` = ceil(total / 10), and 0 when nothing matches.
  - Sets an executor on the `HttpServer`. The default runs every request on one thread, so one slow client blocks everyone.
  - Tests mostly on the service, without HTTP:
    - Filters combine with AND.
    - Numeric filters.
    - A page past the end.
    - Exactly 10 and 11 results.
    - No matches.
  - Plus one end-to-end test that starts the server on port 0.
- Part 2:
  - `finish_time` added to the same field registry as a computed field, so filter, sort and output treat it like any other field.
  - Rounding is implemented once, so `finish_time=2.76` matches what's displayed.
  - The comparator is built from the sort spec:
    - Numbers compare numerically and strings alphabetically.
    - A minus sign reverses only its own key.
    - The final tie-break is `id`, so the order is total.
  - Sorts before paging.
  - One validation step turns a request into either a valid query or errors. Errors become 400 with `{"error": ...}`.
  - Tests:
    - A numeric sort (9.97 against 17.58).
    - Several keys with a descending one.
    - The tie-break.
    - An unknown sort field gives 400.
- Part 3:
  - Paging that's stable under inserts. Either of these is fine if he explains the trade-off:
    - Keyset (cursor) pagination. The response carries an opaque `next` cursor encoding the last row's sort key and id, and the next request returns rows strictly after it in the total order. Rows inserted before the cursor aren't seen, and rows after it may be. The server keeps no state.
    - Snapshot paging. The first page pins a version, the cursor carries it, and the server keeps immutable versions. Perfectly consistent, but it costs memory and needs expiry.
  - `page` keeps working as before, documented as unstable under writes.
  - Concurrency:
    - Data lives in an immutable snapshot that is replaced atomically on write (`AtomicReference<List<Runner>>`, writes serialized), or behind a `ReadWriteLock`.
    - Readers never see a half-applied write and never block each other.
  - Ids from `UUID.randomUUID()`. POST validates and returns 201.
  - Bonus: idempotent POSTs (an idempotency key or a natural key such as bib number), because the timing system retries.

Common mistakes:
- Part 1:
  - The default single-threaded `HttpServer` executor.
  - Reflection over record components, so `marathon_name` never matches `marathonName`.
  - Gson's default camelCase names in the output. Gson's `LOWER_CASE_WITH_UNDERSCORES` policy turns `avgHeartbeat` into `avg_heartbeat`, not `avgheartbeat`. Raise it only if he claims the names match the spec.
  - Comparing doubles numerically against the parsed input, so `15.30` matches, unlike the old API. Probe it.
  - `Content-Length` taken from `String.length()` instead of the byte length.
  - `subList` off-by-one on the last page.
  - A page past the end throwing `IndexOutOfBoundsException`.
  - No tests below the HTTP layer.
- Part 2:
  - Sorting numbers as strings.
  - `finish_time` computed in several places with different rounding.
  - Sorting after paging, so only the page gets sorted.
  - No tie-break, so the order depends on insertion order, which breaks in Part 3.
  - Validation scattered through the handler as ad-hoc try/catch.
- Part 3:
  - `CopyOnWriteArrayList` or `Collections.synchronizedList`, then sorting and paging without taking one consistent snapshot first.
  - A `synchronized` handler that serializes every read.
  - A cursor that's just a row offset, which has the same bug as page numbers.
  - Breaking existing `page` clients.
  - Duplicate runners from retried POSTs.

Follow-up and deep-dive questions:
- What should `total` mean while runners are being added?
- How does your cursor behave if a runner's time is corrected after the fact (its sort key changes)?
- Copy-on-write costs O(n) per insert. At 50,000 runners and 10 writes a second, is that fine? What changes at 5 million?
- Every query is a full scan. When does that stop being acceptable? How would you index for the common query (marathon + sex, sorted by finish_time)?
- How do you make POST idempotent when the timing system retries?
- Would you add caching headers (ETag, Cache-Control) to results pages? What would the ETag be?
- If you need a breaking change to the response, how do you version the API?
