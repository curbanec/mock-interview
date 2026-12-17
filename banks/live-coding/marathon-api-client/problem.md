# Marathon API Client
Mode: live-coding
Source: HackerRank REST API question "Fastest Runner" (practiced locally in ~/Downloads/marathon-practice), turned into a three-part client-library exercise

## Part 1
Ground rules for the whole exercise: we're looking for good code and good software design, and it's up to you to decide what that means. Your code should be readable and maintainable. Include unit tests for normal operation and edge cases; 100% coverage isn't needed. Other teams will use your code, from many threads at the same time. Use standard Java 21 and Maven; Gson is already on the classpath for JSON.

A marathon results API lists runners. You call it as `GET <base url>?marathon_name=<name>&sex=<sex>&page=<n>`. Every query parameter except `page` is an exact-match filter on the runner field with that name, so `sex=female&page=2` returns the second page of female runners, and `age=34` works too. Results come 10 per page, and pages are numbered from 1. The response has `page`, `per_page`, `total` (how many records match), `total_pages`, and `data`, an array of runners. Each runner has `id`, `name`, `sex`, `age`, `country`, `marathon_name`, `average_speed`, `distance_run` and a few more fields.

A local copy of the API is in `mockapi.MockMarathonApi`. Start it from code with `MockMarathonApi.start()`: it's `AutoCloseable`, and `baseUrl()` gives you its URL. Or run its `main` and browse to `http://localhost:8089/api/marathon?marathon_name=Cityscape%20Marathon&sex=female&page=1`. You don't need to read its source.

Several teams query this API, and each one has copy-pasted its own pagination loop. Write a small client library they can all share. A caller passes any combination of filters, field name to value, and gets back the matching runners as Java objects. Callers that only need the first few matches shouldn't pay for pages they never look at.

Then use your client to answer three questions. How many runners from Falkland Islands (Malvinas) are there across all marathons? Who is the first runner listed in Alpine Ridge Marathon who is 75 or older? Who is the oldest runner in Sunset Serenity Marathon?

## Part 2
The real API is a lot less reliable than the mock you've been using. Restart the mock with `MockMarathonApi.start(MockMarathonApi.Config.flaky())`, or run its `main` with `--flaky`. Now some requests fail with HTTP 503. When the API is overloaded it answers HTTP 429 with a `Retry-After` header: the number of seconds to wait before sending it anything else. And some requests hang for 30 seconds or more.

Make your client return correct results in spite of this, and fail clearly when the API is really down. Other teams call your client while serving their own users, so a call must never hang.

## Part 3
Exports are too slow. A full export, with no filters, is 49 pages, and in production each request takes about 200 ms, so it takes over 10 seconds. Restart the mock with `MockMarathonApi.start(MockMarathonApi.Config.flaky().withLatencyMillis(200).withMaxInFlight(4))`, or run its `main` with `--flaky --latency=200 --max-in-flight=4`.

Make fetching all the pages of a query much faster. The API allows at most 4 requests in flight from your client at once, and answers 429 to any beyond that. Results must come back in the same order as before, and everything from Part 2 still applies. The mock's `stats()` shows what it saw, including the peak number of requests in flight.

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
    <artifactId>marathon-api-client</artifactId>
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

Context: each part is a ~25-minute live-coding round. The mock serves 488 fixed (seeded) runners: 3 marathons × 2 sexes, 81–82 runners each. That's 9 pages per marathon and sex, 17 per marathon, and 49 unfiltered. `MockMarathonApi.stats()` counts requests, 200s, 400s, 503s, 429s and hangs, plus the peak number in flight. Counts are reset with `resetStats()`. Use these numbers to check his claims. In `flaky()` mode, about 15% of requests get a 503 and about 5% get a 429. A 429 opens a 1-second window in which every request gets another 429. About 2% of requests hang for 30 s. The mock returns 400 for a `page` that isn't a positive integer.

His practice solution (`~/Downloads/marathon-practice`, `Result.java`):
- Swallowed every exception and returned null.
- Fetched page 1 twice.
- Didn't URL-encode `sex`.
- Retried nothing.

His Secret Santa scorecard flagged a retry loop that never stopped. Watch for that in Part 2.

Clarifications to give if asked (stay consistent):
- Part 1: filters are strings. Values compare as text against the JSON value, so `age=34` matches and `average_speed=15.30` doesn't match 15.3. `page` isn't a filter, and what happens if a caller passes it is his call.
- Part 1: no filters means every runner.
- Part 1: the result type, and whether it's a `List`, `Stream`, `Iterator` or something else, is his call. He should say why.
- Part 1, question 3: if several runners share the oldest age, return all of them.
- Part 2, which errors are retryable: his call. 503, 429, timeouts and connection failures are transient. 400 is the caller's bug.
- Part 2, numbers if he asks:
  - A 2 s request timeout is reasonable.
  - About 5 attempts per page.
  - Callers would rather get an error within about 30 s than wait longer.
  - `Retry-After` is always whole seconds here. The HTTP spec also allows a date; mention that only if he asks.
- Part 2: partial results are never acceptable silently. Either every page or an exception.
- Part 2, "really down": the mock isn't running (connection refused) or every request fails. He can test with a port nothing listens on, or with a fake.
- Part 3: the 4-in-flight limit is per client process, across all callers. If he asks whether two concurrent exports may each have 4 in flight, the answer is no.
- Part 3: memory isn't a concern at this size.

Expected results (fixed data):
- Question 1: 41. One request if he uses `total` from page 1, five if he streams every page and counts. Encoding: `URLEncoder` gives `Falkland+Islands+%28Malvinas%29`, and the mock decodes `+` as a space. Hand-replacing spaces with `%20` also works here, because parentheses are legal in a query, so probe with a value containing `&`.
- Question 2: Ivan Russo, age 75. He's record 28 of Alpine Ridge Marathon, on page 3 of 17: a lazy client stops after 3 requests, an eager one makes 17.
- Question 3: Dev Russo and Lena Tran, both 77. It needs all 17 pages. If he returns only one name, ask whether he checked for ties.
- Part 2: with retries, Cityscape / female returns 81 distinct runners every time, typically in 1–3 s. In the reference run, 10 queries took about 120 requests. If he retries a 429 before `Retry-After` has passed, the mock 429s him again and the throttled count climbs.
- Part 3: a full export returns 488 distinct runners in API order.
  - Healthy with 200 ms latency: about 10 s sequentially, about 2.7 s with 4 in flight.
  - Flaky with 200 ms latency and max 4: about 6 s with 4 in flight and retries.
  - `stats().peakInFlight()` counts every arriving request, including rejected ones, so a peak above 4 means he went over the limit.

What a strong solution looks like:
- Part 1:
  - A typed `Runner` record mapped with Gson (`@SerializedName` or a field naming policy), not raw `JsonObject`s.
  - A client with an injected base URL and `HttpClient`, and no per-call state in fields, so one instance is safe to share.
  - Fetches lazily, page by page (an `Iterator`, a `Spliterator`, or a `Stream` built over pages), so `findFirst` stops early.
  - Optionally a separate count method that reads `total` from page 1.
  - Keys and values URL-encoded with `URLEncoder`. Empty results (`total_pages` 0) handled. A clear exception type for API errors.
  - Tests use a fake transport (an interface over "GET this URL, get status and body") or the mock on port 0, and count requests to prove laziness.
- Part 2:
  - Retries per page, not per query.
  - Classifies each response:
    - 200: done.
    - 429: wait for `Retry-After`, capped.
    - 503, timeout or `IOException`: exponential backoff with jitter.
    - Other 4xx and parse errors: fail at once.
  - Bounded attempts, and ideally an overall deadline. A per-request timeout (`HttpRequest.Builder.timeout`) plus `connectTimeout` on the client.
  - A typed exception carrying status and attempts, and no partial results.
  - `InterruptedException` restores the flag and aborts.
  - The retry policy is its own small object, and sleeping goes through an injectable sleeper or clock, so tests run instantly.
  - Tests with a scripted fake:
    - 503, 503, 200 succeeds on attempt 3.
    - A 429 with `Retry-After: 2` sleeps 2 s, on the fake sleeper.
    - 400 isn't retried.
    - Always 503 throws after N attempts.
    - A timeout is retried.
- Part 3:
  - Fetches page 1 for `total_pages`, then pages 2 to N concurrently: a `Semaphore`, a fixed pool of 4, or virtual threads with a `Semaphore`.
  - The limit belongs to the client, shared by all callers, not one per call.
  - Each page fetch reuses the Part 2 retry. Results are assembled by page index, for example futures joined in order.
  - A page that fails for good cancels the rest, and the call throws.
  - The executor's lifecycle is owned: shut down, or a long-lived one owned by the client.
  - A 429's `Retry-After` pauses every worker, not only the one that received it.
  - Strongest: a bounded look-ahead window (prefetch up to 4 pages ahead) keeps Part 1's laziness while going parallel. An eager parallel fetch is acceptable if he names the trade-off.

Common mistakes:
- Part 1:
  - Building URLs by string concatenation. A space makes `URI.create` throw, and `&`, `=` or `+` in a value silently corrupt the query.
  - Reading every page into a list before returning, so callers can't stop early.
  - Fetching page 1 twice.
  - `catch (Exception e) {}`, then returning null or a partial list.
  - Mutable static state.
- Part 2:
  - Retrying every exception, including JSON errors and NPEs.
  - An unbounded retry loop.
  - Restarting the whole query from page 1 when page 7 fails.
  - Ignoring `Retry-After`.
  - No request timeout, so a hang blocks for 30 s.
  - Real `Thread.sleep` in unit tests.
  - Swallowing `InterruptedException`.
  - Returning whatever pages succeeded.
- Part 3:
  - `parallelStream()`, or `CompletableFuture.supplyAsync` without an executor. Both use the common ForkJoinPool (parallelism = cores − 1), so he gets more than 4 in flight on his Mac, then 429s, and blocking IO in the common pool.
  - Adding to a plain `ArrayList` from several threads.
  - Losing page order.
  - A limit per call instead of per client.
  - An executor that's never shut down.
  - One failed page leaving the others running.

Follow-up and deep-dive questions:
- How many requests does each Part 1 question take with your client? Can question 1 be a single request?
- What happens if a filter value contains `&`, `=`, `+` or non-ASCII characters?
- Why is retrying a GET safe? What would change for a POST?
- What's the worst-case time for one page fetch with your retry policy? Why add jitter?
- What if `total_pages` changes between page 1 and page 9 because records are added while you page? Expect duplicates and skips: dedupe by `id`?
- When should the client stop calling the API for a while (circuit breaker)? How would it tell callers?
- If 10 instances of the calling service each run your client, how do you keep to a global limit of 4?
- What do virtual threads change here, and what don't they change?
