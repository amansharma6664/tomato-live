import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.regex.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** java scripts/Simulator.java [baseUrl] [orders] [riders]    (server needs EVAL_ENABLED=true) */
public class Simulator {
    static final double LAT = 23.68, LNG = 86.97;
    static final HttpClient http = HttpClient.newHttpClient();
    static String base = "http://localhost:8080";
    static final Map<Long, Long> assigned = new ConcurrentHashMap<>();
    static final AtomicInteger delivered = new AtomicInteger(), doubles = new AtomicInteger(),
            overloads = new AtomicInteger(), failures = new AtomicInteger();

    record Actor(long id, String token) {}
    record Job(long order, long since, boolean picked) {}

    public static void main(String[] args) throws Exception {
        if (args.length > 0) base = args[0];
        int orderCount = args.length > 1 ? Integer.parseInt(args[1]) : 200;
        int riderCount = args.length > 2 ? Integer.parseInt(args[2]) : 100;
        String actors = call("POST", "/api/eval/actors", null, "{\"riders\":" + riderCount
                + ",\"restaurants\":10,\"customers\":50,\"near\":{\"lat\":" + LAT + ",\"lng\":" + LNG
                + "},\"rider_capacity\":2}", Map.of());
        int r = actors.indexOf("\"restaurants\""), c = actors.indexOf("\"customers\"");
        var riders = parse(actors.substring(0, r));
        var restaurants = parse(actors.substring(r, c));
        var customers = parse(actors.substring(c));

        var pool = Executors.newScheduledThreadPool(40);
        for (Actor rider : riders) pool.scheduleWithFixedDelay(riderLoop(rider),
                ThreadLocalRandom.current().nextInt(1000), 1500, TimeUnit.MILLISECONDS);
        for (int i = 0; i < orderCount; i++) {
            int n = i;
            pool.schedule(() -> placeOrder(n, customers.get(n % customers.size()),
                    restaurants.get(n % restaurants.size())), 3000 + i * 120_000L / orderCount, TimeUnit.MILLISECONDS);
        }
        long end = System.currentTimeMillis() + 300_000;
        while (delivered.get() < orderCount && System.currentTimeMillis() < end) {
            Thread.sleep(5000);
            System.out.println("assigned=" + assigned.size() + " delivered=" + delivered.get()
                    + " failedCalls=" + failures.get());
        }
        pool.shutdownNow();
        System.out.println("RESULT delivered=" + delivered.get() + "/" + orderCount
                + " doubleAssignments=" + doubles.get() + " capacityViolations=" + overloads.get());
        System.exit(doubles.get() + overloads.get() == 0 ? 0 : 1);
    }

    static void placeOrder(int n, Actor customer, Actor restaurant) {
        try {
            var rnd = ThreadLocalRandom.current();
            String order = call("POST", "/api/orders", customer.token(), "{\"restaurant_id\":" + restaurant.id()
                    + ",\"items\":[{\"name\":\"Thali\",\"qty\":1,\"price\":200}],\"delivery\":{\"lat\":"
                    + (LAT + rnd.nextDouble(-0.02, 0.02)) + ",\"lng\":" + (LNG + rnd.nextDouble(-0.02, 0.02)) + "}}",
                    Map.of("Idempotency-Key", "sim-" + UUID.randomUUID()));
            long id = parseLong(order, "\"id\":(\\d+)");
            pay(id);
            status(id, restaurant.token(), "ACCEPTED");
            status(id, restaurant.token(), "READY");
        } catch (Exception e) {
            failures.incrementAndGet();
        }
    }

    static Runnable riderLoop(Actor rider) {
        List<Job> jobs = new ArrayList<>();
        var rnd = ThreadLocalRandom.current();
        double[] pos = {LAT + rnd.nextDouble(-0.02, 0.02), LNG + rnd.nextDouble(-0.02, 0.02)};
        long[] lastPing = {0};
        String path = "/api/riders/" + rider.id();
        return () -> {
            try {
                long now = System.currentTimeMillis();
                if (now - lastPing[0] >= 5000) {
                    pos[0] += ThreadLocalRandom.current().nextDouble(-0.001, 0.001);
                    pos[1] += ThreadLocalRandom.current().nextDouble(-0.001, 0.001);
                    call("POST", path + "/location", rider.token(),
                            "{\"lat\":" + pos[0] + ",\"lng\":" + pos[1] + "}", Map.of());
                    lastPing[0] = now;
                }
                Matcher m = Pattern.compile("\"offer_id\":(\\d+),\"order_id\":(\\d+)")
                        .matcher(call("GET", path + "/offers", rider.token(), null, Map.of()));
                while (m.find()) {
                    long order = Long.parseLong(m.group(2));
                    try {
                        call("POST", path + "/offers/" + m.group(1) + "/accept", rider.token(), "", Map.of());
                    } catch (Exception rejected) {
                        continue; // expired or full: a correct refusal
                    }
                    if (assigned.putIfAbsent(order, rider.id()) != null) doubles.incrementAndGet();
                    jobs.add(new Job(order, now, false));
                    if (jobs.size() > 2) overloads.incrementAndGet();
                }
                for (Job j : List.copyOf(jobs)) {
                    if (now - j.since() < 6000) continue;
                    status(j.order(), rider.token(), j.picked() ? "DELIVERED" : "PICKED_UP");
                    jobs.remove(j);
                    if (j.picked()) delivered.incrementAndGet();
                    else jobs.add(new Job(j.order(), now, true));
                }
            } catch (Exception e) {
                failures.incrementAndGet();
            }
        };
    }

    static void status(long order, String token, String status) throws Exception {
        call("POST", "/api/orders/" + order + "/status", token, "{\"status\":\"" + status + "\"}", Map.of());
    }

    static void pay(long order) throws Exception {
        String body = "{\"id\":\"evt_" + UUID.randomUUID() + "\",\"type\":\"payment.succeeded\",\"data\":{\"order_id\":"
                + order + ",\"amount\":200}}";
        String t = String.valueOf(System.currentTimeMillis() / 1000);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("whsec_aiopen_r2_test".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String v1 = HexFormat.of().formatHex(mac.doFinal((t + "." + body).getBytes(StandardCharsets.UTF_8)));
        call("POST", "/api/payments/webhook", null, body, Map.of("X-Signature", "t=" + t + ",v1=" + v1));
    }

    static String call(String method, String path, String token, String body, Map<String, String> headers)
            throws Exception {
        var req = HttpRequest.newBuilder(URI.create(base + path)).header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        headers.forEach(req::header);
        var res = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 300) throw new IllegalStateException(res.statusCode() + " " + res.body());
        return res.body();
    }

    static List<Actor> parse(String json) {
        List<Actor> list = new ArrayList<>();
        Matcher m = Pattern.compile("\"id\":(\\d+),\"token\":\"([^\"]+)\"").matcher(json);
        while (m.find()) list.add(new Actor(Long.parseLong(m.group(1)), m.group(2)));
        return list;
    }

    static long parseLong(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        if (!m.find()) throw new IllegalStateException(text);
        return Long.parseLong(m.group(1));
    }
}
