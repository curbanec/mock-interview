# Marathon Leaderboard
Mode: live-coding
Source: HackerRank REST API question "Fastest Runner" (practiced locally in ~/Downloads/marathon-practice), extended into three live-coding parts

## Part 1
Ground rules for the whole exercise: we're looking for good code and good software design, and it's up to you to decide what that means. Your code should be readable and maintainable. Include unit tests for normal operation and edge cases; 100% coverage isn't needed. Your code may be used by many users at the same time. Use standard Java 21 and Maven; Gson is already on the classpath for JSON.

A marathon results API lists runners. You call it as `GET <base url>?marathon_name=<name>&sex=<sex>&page=<n>`. Every query parameter except `page` is an exact-match filter on the runner field with that name, so `sex=female&page=2` returns the second page of female runners. Results come 10 per page, and pages are numbered from 1. The response has `page`, `per_page`, `total` (how many records match), `total_pages`, and `data`, an array of runners. Each runner has, among other fields, `name`, `marathon_name`, `sex`, `age`, `average_speed` in km/h and `distance_run` in km.

A local copy of the API is in `mockapi.MockMarathonApi`. Start it from code with `MockMarathonApi.start()`: it's `AutoCloseable`, and `baseUrl()` gives you its URL. Or run its `main` and browse to `http://localhost:8089/api/marathon?marathon_name=Cityscape%20Marathon&sex=female&page=1`. You don't need to read its source.

Write a function that, given a marathon name and a sex, returns the name of the fastest runner of that sex in that marathon. The fastest runner is the one who took the least time, where time is `distance_run / average_speed`. Round the time to 2 decimal places before comparing. If two runners have the same time, the name that comes first alphabetically wins.

Example: Cityscape Marathon, female → Gretchen Cummings.

## Part 2
The race organisers want a results page for each marathon. Given a marathon name, build two things. First, for each sex, the top 10 runners with their rank and time. Runners whose rounded times are equal share a rank, and the next rank skips, so ranks go 1, 2, 2, 4. Within a shared rank, list names alphabetically. Second, for each sex, the winner of each age group: 18–29, 30–39, 40–49, 50–59, and 60 and over, using the same rules as Part 1.

Building one results page must not fetch any runner from the API more than once.

Example: in Sunset Serenity Marathon, Liam Adams and Marcus Bell both finish in 2.64 hours, so the men's top 10 starts with Liam Adams at rank 1, Marcus Bell at rank 1, and the next runner at rank 3.

## Part 3
On race day the results page is on a big screen at the finish line and on thousands of phones, all refreshing every few seconds. The organisers' API is slow, about 100 ms per request, and they've asked us to call it as little as possible. Change your program so that, however many viewers ask at the same time, it calls the API for a given marathon at most once every 30 seconds. Every viewer must see results that are at most 30 seconds old, and viewers of one marathon must never wait on a fetch for a different marathon.

To try it against a slow API, start the mock with `MockMarathonApi.start(MockMarathonApi.Config.healthy().withLatencyMillis(100))`. Its `stats().requests()` tells you how many requests reached it.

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
    <artifactId>marathon-leaderboard</artifactId>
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

### src/main/java/mockapi/MockMarathonApi.java

```java
package mockapi;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/*
 * Local stand-in for the marathon API from the HackerRank "Fastest Runner" question.
 * Exercise infrastructure: you don't need to read or change this file.
 *
 *   GET http://localhost:8089/api/marathon?marathon_name=<name>&sex=<sex>&page=<n>
 *
 * Start it from code (a main or a test):
 *
 *   try (MockMarathonApi api = MockMarathonApi.start()) {
 *       String url = api.baseUrl();   // http://localhost:8089/api/marathon
 *       ...
 *   }
 *
 * Or run main() and explore it in a browser or with curl:
 *   http://localhost:8089/api/marathon?marathon_name=Cityscape%20Marathon&sex=female&page=1
 */
public final class MockMarathonApi implements AutoCloseable {

    public static final int DEFAULT_PORT = 8089;
    public static final int PER_PAGE = 10;
    private static final int HANG_MILLIS = 30_000;

    /** How the mock behaves. Use a preset, then adjust with the with* methods. */
    public record Config(int port, int latencyMillis, double unavailableRate, double throttleRate,
                         double hangRate, int maxInFlight) {

        public static Config healthy() {
            return new Config(DEFAULT_PORT, 0, 0, 0, 0, Integer.MAX_VALUE);
        }

        public static Config flaky() {
            return new Config(DEFAULT_PORT, 0, 0.15, 0.05, 0.02, Integer.MAX_VALUE);
        }

        /** Port 0 picks a free port; read it back from baseUrl(). */
        public Config withPort(int port) {
            return new Config(port, latencyMillis, unavailableRate, throttleRate, hangRate, maxInFlight);
        }

        public Config withLatencyMillis(int latencyMillis) {
            return new Config(port, latencyMillis, unavailableRate, throttleRate, hangRate, maxInFlight);
        }

        public Config withMaxInFlight(int maxInFlight) {
            return new Config(port, latencyMillis, unavailableRate, throttleRate, hangRate, maxInFlight);
        }
    }

    /** Counters since start (or the last resetStats). */
    public record Stats(int requests, int ok, int badRequest, int unavailable, int throttled, int hung,
                        int peakInFlight) {
    }

    private static final List<Map<String, Object>> RUNNERS = buildData();

    private final Config config;
    private final HttpServer server;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    private final AtomicInteger requests = new AtomicInteger();
    private final AtomicInteger ok = new AtomicInteger();
    private final AtomicInteger badRequest = new AtomicInteger();
    private final AtomicInteger unavailable = new AtomicInteger();
    private final AtomicInteger throttled = new AtomicInteger();
    private final AtomicInteger hung = new AtomicInteger();
    private final AtomicInteger inFlight = new AtomicInteger();
    private final AtomicInteger peakInFlight = new AtomicInteger();
    private final AtomicLong throttledUntilNanos = new AtomicLong(System.nanoTime());

    private MockMarathonApi(Config config) throws IOException {
        this.config = config;
        this.server = HttpServer.create(new InetSocketAddress("localhost", config.port()), 0);
        server.createContext("/api/marathon", this::handle);
        server.setExecutor(executor);
        server.start();
    }

    public static MockMarathonApi start() throws IOException {
        return start(Config.healthy());
    }

    public static MockMarathonApi start(Config config) throws IOException {
        return new MockMarathonApi(config);
    }

    /** Usage: MockMarathonApi [--flaky] [--latency=<ms>] [--max-in-flight=<n>] [--port=<n>] */
    public static void main(String[] args) throws IOException {
        Config config = Config.healthy();
        for (String arg : args) {
            if (arg.equals("--flaky")) {
                config = Config.flaky().withPort(config.port()).withLatencyMillis(config.latencyMillis())
                        .withMaxInFlight(config.maxInFlight());
            } else if (arg.startsWith("--latency=")) {
                config = config.withLatencyMillis(Integer.parseInt(arg.substring("--latency=".length())));
            } else if (arg.startsWith("--max-in-flight=")) {
                config = config.withMaxInFlight(Integer.parseInt(arg.substring("--max-in-flight=".length())));
            } else if (arg.startsWith("--port=")) {
                config = config.withPort(Integer.parseInt(arg.substring("--port=".length())));
            } else {
                throw new IllegalArgumentException("Unknown argument: " + arg);
            }
        }
        MockMarathonApi api = start(config);
        System.out.println("Mock marathon API running with " + config);
        System.out.println("Try " + api.baseUrl() + "?marathon_name=Cityscape%20Marathon&sex=female&page=1");
        System.out.println("Ctrl+C (or the stop button) to stop.");
    }

    public String baseUrl() {
        return "http://localhost:" + server.getAddress().getPort() + "/api/marathon";
    }

    public Stats stats() {
        return new Stats(requests.get(), ok.get(), badRequest.get(), unavailable.get(), throttled.get(),
                hung.get(), peakInFlight.get());
    }

    public void resetStats() {
        for (AtomicInteger counter : List.of(requests, ok, badRequest, unavailable, throttled, hung, peakInFlight)) {
            counter.set(0);
        }
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }

    // ------------------------------------------------------------------ request handling

    private void handle(HttpExchange ex) throws IOException {
        requests.incrementAndGet();
        try (ex) {
            if (!ex.getRequestMethod().equals("GET")) {
                send(ex, 405, "{\"error\":\"only GET is supported\"}");
                return;
            }

            ThreadLocalRandom random = ThreadLocalRandom.current();
            if (random.nextDouble() < config.hangRate()) {
                // Never counted as in flight: the client may have given up long before this returns.
                hung.incrementAndGet();
                sleep(HANG_MILLIS);
                respond(ex);
                return;
            }

            int now = inFlight.incrementAndGet();
            peakInFlight.accumulateAndGet(now, Math::max);
            try {
                if (now > config.maxInFlight()) {
                    throttle(ex, 1);
                    return;
                }
                sleep(config.latencyMillis());

                long waitNanos = throttledUntilNanos.get() - System.nanoTime();
                if (waitNanos > 0) {
                    throttle(ex, (int) Math.ceil(waitNanos / 1e9));
                    return;
                }
                double roll = random.nextDouble();
                if (roll < config.unavailableRate()) {
                    unavailable.incrementAndGet();
                    send(ex, 503, "{\"error\":\"service unavailable, try again\"}");
                    return;
                }
                if (roll < config.unavailableRate() + config.throttleRate()) {
                    throttledUntilNanos.set(System.nanoTime() + 1_000_000_000L);
                    throttle(ex, 1);
                    return;
                }
                respond(ex);
            } finally {
                inFlight.decrementAndGet();
            }
        } catch (IOException e) {
            // The client hung up (for example after its own timeout). Nothing to do.
        }
    }

    private void throttle(HttpExchange ex, int retryAfterSeconds) throws IOException {
        throttled.incrementAndGet();
        ex.getResponseHeaders().set("Retry-After", String.valueOf(retryAfterSeconds));
        send(ex, 429, "{\"error\":\"too many requests\"}");
    }

    private void respond(HttpExchange ex) throws IOException {
        Map<String, String> params = parseQuery(ex.getRequestURI().getRawQuery());

        int page = 1;
        if (params.containsKey("page")) {
            try {
                page = Integer.parseInt(params.get("page"));
            } catch (NumberFormatException e) {
                page = 0;
            }
            if (page < 1) {
                badRequest.incrementAndGet();
                send(ex, 400, "{\"error\":\"page must be a positive integer\"}");
                return;
            }
        }

        List<Map<String, Object>> matches = new ArrayList<>();
        for (Map<String, Object> runner : RUNNERS) {
            boolean match = true;
            for (Map.Entry<String, String> filter : params.entrySet()) {
                if (filter.getKey().equals("page")) {
                    continue;
                }
                Object value = runner.get(filter.getKey());
                if (value == null || !String.valueOf(value).equals(filter.getValue())) {
                    match = false;
                    break;
                }
            }
            if (match) {
                matches.add(runner);
            }
        }

        int total = matches.size();
        int totalPages = (total + PER_PAGE - 1) / PER_PAGE;
        int from = Math.min((page - 1) * PER_PAGE, total);
        List<Map<String, Object>> pageData = matches.subList(from, Math.min(from + PER_PAGE, total));

        StringBuilder sb = new StringBuilder();
        sb.append("{\"page\":").append(page)
                .append(",\"per_page\":").append(PER_PAGE)
                .append(",\"total\":").append(total)
                .append(",\"total_pages\":").append(totalPages)
                .append(",\"data\":[");
        for (int i = 0; i < pageData.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            appendObject(sb, pageData.get(i));
        }
        sb.append("]}");
        ok.incrementAndGet();
        send(ex, 200, sb.toString());
    }

    private static void send(HttpExchange ex, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, body.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(body);
        }
    }

    private static void sleep(int millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> out = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String key = eq < 0 ? pair : pair.substring(0, eq);
            String value = eq < 0 ? "" : pair.substring(eq + 1);
            out.put(URLDecoder.decode(key, StandardCharsets.UTF_8), URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
        return out;
    }

    private static void appendObject(StringBuilder sb, Map<String, Object> obj) {
        sb.append('{');
        boolean first = true;
        for (Map.Entry<String, Object> e : obj.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append('"').append(e.getKey()).append("\":");
            Object v = e.getValue();
            if (v instanceof String s) {
                sb.append('"').append(s.replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
            } else {
                sb.append(v);
            }
        }
        sb.append('}');
    }

    // ------------------------------------------------------------------ data

    private static final String CITY = "Cityscape Marathon";
    private static final String SUNSET = "Sunset Serenity Marathon";
    private static final String ALPINE = "Alpine Ridge Marathon";
    private static final int GENERATED_PER_GROUP = 80;

    private static List<Map<String, Object>> buildData() {
        Random rnd = new Random(2026);
        String[] firsts = {"Ava", "Ben", "Cara", "Dev", "Elena", "Finn", "Grace", "Hugo", "Iris", "Jack",
                "Kira", "Leo", "Mila", "Noah", "Olive", "Paul", "Quinn", "Rosa", "Sam", "Tara",
                "Uma", "Vince", "Wren", "Xavi", "Yara", "Zack", "Nora", "Owen", "Lena", "Eli",
                "Ada", "Bruno", "Celia", "Dario", "Esme", "Felix", "Gia", "Hana", "Ivan", "June"};
        String[] lasts = {"Abbott", "Brooks", "Castillo", "Dunn", "Ellis", "Fischer", "Garza", "Hayes",
                "Ibarra", "Jensen", "Kowalski", "Lam", "Moreno", "Novak", "Okafor", "Petrov", "Quill",
                "Russo", "Sato", "Tran", "Usman", "Vega", "Walsh", "Young", "Zimmer", "Achebe", "Berg",
                "Costa", "Dube", "Engel", "Fong", "Holm"};
        String[] countries = {"Kenya", "Japan", "Canada", "Brazil", "Norway", "Chile", "India", "Spain",
                "Falkland Islands (Malvinas)", "New Zealand"};
        Set<String> used = new HashSet<>(List.of("Gretchen Cummings", "Victor Hale", "Marcus Bell",
                "Liam Adams", "Priya Nair", "Zoe Carter", "Chloe Diaz", "Tomas Reyes"));

        String[] marathons = {CITY, SUNSET, ALPINE};
        String[] sexes = {"female", "male"};

        Map<String, List<Map<String, Object>>> groups = new LinkedHashMap<>();
        for (String marathon : marathons) {
            for (String sex : sexes) {
                List<Map<String, Object>> list = new ArrayList<>();
                for (int i = 0; i < GENERATED_PER_GROUP; i++) {
                    String name;
                    do {
                        name = firsts[rnd.nextInt(firsts.length)] + " " + lasts[rnd.nextInt(lasts.length)];
                    } while (!used.add(name));
                    double dist = round(20 + rnd.nextDouble() * 22.195, 3);
                    double hours = 3.05 + rnd.nextDouble() * 2.9;           // 3.05h to 5.95h
                    double speed = round(dist / hours, 2);
                    list.add(runner(rnd, name, sex, marathon, dist, speed, countries));
                }
                groups.put(marathon + "|" + sex, list);
            }
        }

        // Hand-placed runners: the edge cases of the original question.
        groups.get(CITY + "|female").add(runner(rnd, "Gretchen Cummings", "female", CITY, 42.195, 15.30, countries));
        groups.get(CITY + "|male").add(3, runner(rnd, "Victor Hale", "male", CITY, 42.195, 16.88, countries));
        groups.get(SUNSET + "|male").add(2, runner(rnd, "Marcus Bell", "male", SUNSET, 42.195, 16.01, countries));
        groups.get(SUNSET + "|male").add(57, runner(rnd, "Liam Adams", "male", SUNSET, 42.195, 15.96, countries));
        groups.get(SUNSET + "|female").add(41, runner(rnd, "Priya Nair", "female", SUNSET, 42.195, 17.58, countries));
        groups.get(ALPINE + "|female").add(1, runner(rnd, "Zoe Carter", "female", ALPINE, 42.195, 16.88, countries));
        groups.get(ALPINE + "|female").add(runner(rnd, "Chloe Diaz", "female", ALPINE, 42.195, 16.88, countries));
        groups.get(ALPINE + "|male").add(0, runner(rnd, "Tomas Reyes", "male", ALPINE, 42.195, 15.30, countries));

        // Interleave female and male within each marathon, so the filters matter.
        List<Map<String, Object>> all = new ArrayList<>();
        for (String marathon : marathons) {
            List<Map<String, Object>> f = groups.get(marathon + "|female");
            List<Map<String, Object>> m = groups.get(marathon + "|male");
            for (int i = 0; i < Math.max(f.size(), m.size()); i++) {
                if (i < f.size()) {
                    all.add(f.get(i));
                }
                if (i < m.size()) {
                    all.add(m.get(i));
                }
            }
        }
        for (Map<String, Object> runner : all) {
            runner.put("number_of_participants", all.size());
        }
        return List.copyOf(all);
    }

    private static Map<String, Object> runner(Random rnd, String name, String sex, String marathon,
                                              double dist, double avgSpeed, String[] countries) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("name", name);
        r.put("sex", sex);
        r.put("id", new UUID(rnd.nextLong(), rnd.nextLong()).toString());
        r.put("age", 18 + rnd.nextInt(60));
        r.put("top_speed", round(avgSpeed + 2 + rnd.nextDouble() * 4, 2));
        r.put("bottom_speed", round(Math.max(1, avgSpeed - 2 - rnd.nextDouble() * 3), 2));
        r.put("average_speed", avgSpeed);
        r.put("avgheartbeat", 100 + rnd.nextInt(70));
        r.put("distance_run", dist);
        r.put("marathon_name", marathon);
        r.put("country", countries[rnd.nextInt(countries.length)]);
        r.put("number_of_participants", 0);
        r.put("personal_best_time", 2000 + rnd.nextInt(3000));
        r.put("stops_taken", rnd.nextInt(8));
        r.put("position", 1 + rnd.nextInt(150));
        return r;
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
```

## Interviewer notes (never shown to the candidate)

Context: each part is a ~25-minute live-coding round. Part 1 is the HackerRank question he already solved in practice, held to production standards this time. The mock serves 488 fixed (seeded) runners: 3 marathons × 2 sexes with 81–82 runners each. That's 9 pages per marathon and sex, 17 per marathon, and 49 unfiltered. The mock is in the starter code; he may run its `main` from IntelliJ or start it from tests.

His practice solution (in ~/Downloads/marathon-practice, `Result.java`) had these habits. Watch for them, and raise them in the debrief if they come back:
- `catch (Exception e) {}` swallowing errors, then returning null or "".
- Page 1 fetched twice: once for `total_pages`, then again in the loop, so 10 requests instead of 9.
- `sex` concatenated into the URL without encoding.
- Sorting the whole list to take the first element.
- A `System.out.print` debugging line left in.
- A hard-coded static base URL, so the code can't be tested against a fake or a random port.

Clarifications to give if asked (stay consistent):
- Sexes are `female` and `male`. Names are unique within a marathon.
- Unknown marathon, or nobody matches: his call, but it must be explicit (an empty `Optional` or an exception), never null or "" by accident.
- Rounding is half-up to 2 decimals. `Math.round(t * 100) / 100.0` and `BigDecimal` `HALF_UP` give the same result for every runner in this data. If he raises floating point, say it's a fair concern and let him decide.
- The API is healthy for Parts 1 and 2, but he still decides what happens on a non-200 response or an `IOException`. Swallowing it isn't acceptable.
- Part 2, ties at the cutoff: include everyone whose rank is 10 or better, so a top 10 can have more than 10 names. Cityscape men has 11.
- Part 2: ages run from 18 to 77. Bands are inclusive (30–39 includes 30 and 39). An overall winner can also win their age group. Every band has runners in this data, but he should say what an empty band would do.
- Part 2: the output is a data structure. Printing is optional and not graded.
- Part 3: age is counted from when the fetch started. A viewer who arrives while a refresh is in flight may wait for it or get the previous results. That's his choice, but he must say which and why.
- Part 3: if a refresh fails, keep serving the last good results if there are any. If there have never been any, the viewer gets an error. Trying again on the next request is fine.
- Part 3: one process, in memory, no external cache. A handful of marathons, thousands of viewers each.

Expected results (fixed data):
- Part 1 (9 requests per query is the minimum):
  - Cityscape / female → Gretchen Cummings (2.76). She's the last record on page 9 of 9.
  - Cityscape / male → Victor Hale (2.50). He's also the fastest in Cityscape overall, so a missing sex filter turns Cityscape / female into Victor Hale.
  - Sunset Serenity / female → Priya Nair (2.40). She's the fastest woman in the whole dataset, so a missing marathon filter returns her for every women's query.
  - Sunset Serenity / male → Liam Adams. Liam (2.6438) and Marcus Bell (2.6355) both round to 2.64. Without rounding the answer is Marcus Bell.
  - Alpine Ridge / female → Chloe Diaz. Exact tie with Zoe Carter (2.50), and Zoe is listed first.
  - Alpine Ridge / male → Tomas Reyes (2.76). He's the first record on page 1.
- Part 2, top 10 (rank, name, time). Fetching each marathon once is 17 requests, or 18 as two queries filtered by sex.
  - Cityscape women: 1 Gretchen Cummings 2.76; 2 Felix Berg 3.11; 2 Uma Berg 3.11; 4 Felix Kowalski 3.14; 5 June Quill 3.15; 6 Ben Abbott 3.21; 7 Felix Vega 3.23; 7 Hugo Petrov 3.23; 9 Celia Okafor 3.24; 10 Ivan Castillo 3.26.
  - Cityscape men: 1 Victor Hale 2.50; 2 Zack Usman 3.07; 3 Leo Walsh 3.10; 4 Rosa Russo 3.14; 5 Owen Brooks 3.16; 6 Leo Brooks 3.18; 7 Xavi Castillo 3.20; 8 Finn Berg 3.32; 9 Ava Quill 3.34; 9 Esme Quill 3.34; 9 Hugo Holm 3.34. That's 11 names.
  - Sunset Serenity women: 1 Priya Nair 2.40; 2 Rosa Sato 3.09; 3 Elena Usman 3.16; 4 Zack Brooks 3.18; 5 Owen Ibarra 3.26; 6 Ben Walsh 3.27; 7 Quinn Novak 3.29; 8 Grace Quill 3.31; 9 Wren Zimmer 3.38; 10 Felix Lam 3.45.
  - Sunset Serenity men: 1 Liam Adams 2.64; 1 Marcus Bell 2.64; 3 Grace Moreno 3.08; 3 Paul Young 3.08; 5 Ada Costa 3.15; 6 Felix Zimmer 3.16; 7 Cara Dunn 3.24; 8 Dario Ellis 3.25; 9 Quinn Quill 3.31; 10 Quinn Jensen 3.32.
  - Alpine Ridge women: 1 Chloe Diaz 2.50; 1 Zoe Carter 2.50; 3 Hugo Okafor 3.08; 4 Lena Jensen 3.10; 5 Celia Ibarra 3.13; 5 Esme Costa 3.13; 7 Ivan Costa 3.16; 8 Ava Petrov 3.22; 9 Kira Fong 3.24; 10 Jack Achebe 3.27.
  - Alpine Ridge men: 1 Tomas Reyes 2.76; 2 Olive Lam 3.08; 3 Paul Tran 3.10; 4 Eli Fong 3.13; 5 Mila Garza 3.16; 6 Quinn Ellis 3.17; 7 Nora Brooks 3.19; 8 Cara Jensen 3.27; 8 Zack Tran 3.27; 10 Quinn Fong 3.39.
- Part 2, age-group winners (18–29 / 30–39 / 40–49 / 50–59 / 60+):
  - Cityscape women: Uma Berg / June Quill / Felix Kowalski / Yara Usman / Gretchen Cummings.
  - Cityscape men: Leo Brooks / Owen Brooks / Finn Berg / Leo Walsh / Victor Hale.
  - Sunset Serenity women: Priya Nair / Wren Zimmer / Owen Ibarra / Zack Brooks / Rosa Sato.
  - Sunset Serenity men: Grace Moreno / Marcus Bell / Liam Adams / Paul Young / Dario Ellis.
  - Alpine Ridge women: Tara Tran / Chloe Diaz / Lena Jensen / Esme Costa / Zoe Carter.
  - Alpine Ridge men: Olive Lam / Mila Garza / Paul Tran / Cara Jensen / Tomas Reyes.
- Part 3: with the mock at 100 ms latency, any number of concurrent viewers of one marathon inside a 30-second window should cost 17 (or 18) requests in total. Two marathons requested together should take about as long as one.

What a strong solution looks like:
- Part 1:
  - HTTP and JSON sit behind a small interface (a "runner source") that returns typed runners (a record).
  - Picking the fastest is a pure function over that list, so it can be tested without the network.
  - The base URL and `HttpClient` are injected.
  - Fetches page 1, reads `total_pages`, then fetches pages 2 to N. Every parameter is URL-encoded.
  - One comparator (rounded time, then name), with `min` rather than a full sort.
  - A non-200 response or `IOException` becomes a clear exception. `InterruptedException` restores the interrupt flag.
  - Tests against a fake source: a tie only after rounding, an exact tie, no runners, one runner.
- Part 2:
  - Fetches the marathon once and computes both views in memory from the same list.
  - Rounded time is computed in one place, for example a `Result` record with a precomputed time, and shared by Part 1 and Part 2. One comparator, not three copies of the rounding.
  - Ranking is a pure function over the sorted list (standard competition ranking: rank = 1 + index of the first runner with that time).
  - Age bands are an enum or a small range type, not if-chains scattered around.
  - Output types are immutable records.
  - Tests: a shared rank and then a skip; a tie at the cutoff includes everyone; band boundaries (29/30, 59/60).
- Part 3:
  - A cache keyed by marathon, holding results and fetch time.
  - Single flight per key: concurrent misses for the same marathon share one in-flight fetch (`ConcurrentHashMap<String, CompletableFuture<…>>`, or a lock per key). Different marathons never block each other.
  - The clock is injected (`java.time.Clock` or a `LongSupplier`), so expiry is tested without sleeping.
  - A failed fetch never replaces good results, and isn't cached as if it were a success.
  - Bonus: stale-while-revalidate (serve the old results and refresh in the background).
  - Tests:
    - Two calls within 30 s make one fetch, and a call after 30 s refetches.
    - N threads released together by a latch cause one fetch: a fake source counts calls and blocks until released.
    - A failure keeps the previous results.

Common mistakes:
- Not URL-encoding the marathon name: `URI.create` throws on the space.
- Comparing unrounded times and rounding only for display: Sunset Serenity men gives Marcus Bell.
- Rounding with `String.format` and comparing the strings.
- Dense ranks (1, 1, 2) instead of competition ranks (1, 1, 3). Cutting the top 10 at exactly 10 rows in the middle of a tie.
- Part 2: calling the Part 1 function once per sex and age band, which is about 90 requests per page and breaks the fetch-once rule.
- Part 3: check-then-act. He reads the cache, finds nothing, fetches and stores, so every concurrent viewer fetches. His Secret Santa scorecard flagged a check-then-act race with the same shape.
- Part 3: a `synchronized` method around everything, so one slow marathon blocks all the others.
- Part 3: blocking HTTP inside `ConcurrentHashMap.computeIfAbsent`. It holds a bin lock, so it can stall unrelated keys, and its contract asks for short computations.
- Part 3: caching a failed future forever.
- Part 3: `System.currentTimeMillis()` called directly, so the only possible test is a 30-second sleep.
- Part 3: mutable result lists shared between viewers.

Follow-up and deep-dive questions:
- How many requests does each part make? What's the minimum, and why?
- Why round before comparing? Give an example where it changes the answer. Is `Math.round(t * 100) / 100.0` exact? What would `BigDecimal` change?
- What happens if a runner is added to the API while you're paging? You can see someone twice or miss someone. Dedupe by `id`? Re-read `total`?
- Part 3: what exactly is shared between two concurrent viewers? What happens when 1,000 viewers arrive at second 30.001? What if one fetch takes longer than 30 s?
- Part 3: when does stale-while-revalidate beat making viewers wait for the refresh?
- How does this change with 10 app servers behind a load balancer instead of one process?
- How would you test the single-flight behavior deterministically, without sleeps?
