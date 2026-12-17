package com.roomiemate.activity;

import io.vertx.core.AbstractVerticle;
import io.vertx.core.Promise;
import io.vertx.core.Vertx;
import io.vertx.core.eventbus.MessageConsumer;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerResponse;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.ext.web.handler.BodyHandler;
import io.vertx.ext.web.handler.CorsHandler;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lightweight non-blocking Vert.x Web verticle providing health, stats,
 * and a Server-Sent Events (SSE) live activity stream backed by the Vert.x EventBus.
 */
public class MainVerticle extends AbstractVerticle {

    private static final String ACTIVITY_CHANNEL = "activity.events";
    private static final long HEARTBEAT_INTERVAL_MS = 15_000L;

    private final long startedAtMs = System.currentTimeMillis();
    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong eventsPublished = new AtomicLong(0);
    private final AtomicInteger activeSseClients = new AtomicInteger(0);

    public static void main(String[] args) {
        Vertx vertx = Vertx.vertx();
        vertx.deployVerticle(new MainVerticle())
                .onFailure(err -> {
                    System.err.println("Failed to deploy MainVerticle: " + err.getMessage());
                    vertx.close();
                });
    }

    @Override
    public void start(Promise<Void> startPromise) {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8081"));

        Router router = Router.router(vertx);
        router.route().handler(CorsHandler.create()
                .addOrigin("*")
                .allowedMethod(HttpMethod.GET)
                .allowedMethod(HttpMethod.POST)
                .allowedMethod(HttpMethod.OPTIONS)
                .allowedHeader("Content-Type"));
        router.route().handler(BodyHandler.create());
        router.route().handler(ctx -> {
            totalRequests.incrementAndGet();
            ctx.next();
        });

        router.get("/health").handler(this::handleHealth);
        router.get("/stats").handler(this::handleStats);
        router.get("/events").handler(this::handleSseStream);
        router.post("/events").handler(this::handlePublishEvent);

        vertx.createHttpServer()
                .requestHandler(router)
                .listen(port)
                .onSuccess(server -> {
                    System.out.println("Vert.x activity-service listening on port " + server.actualPort());
                    startPromise.complete();
                })
                .onFailure(startPromise::fail);
    }

    private void handleHealth(RoutingContext ctx) {
        JsonObject payload = new JsonObject()
                .put("status", "UP")
                .put("service", "roomiemate-activity")
                .put("uptimeMs", System.currentTimeMillis() - startedAtMs)
                .put("eventLoopThread", Thread.currentThread().getName());

        sendJson(ctx, 200, payload);
    }

    private void handleStats(RoutingContext ctx) {
        JsonObject payload = new JsonObject()
                .put("totalRequests", totalRequests.get())
                .put("activeSseClients", activeSseClients.get())
                .put("eventsPublished", eventsPublished.get())
                .put("uptimeMs", System.currentTimeMillis() - startedAtMs);

        sendJson(ctx, 200, payload);
    }

    private void handlePublishEvent(RoutingContext ctx) {
        JsonObject body = ctx.body().asJsonObject();
        JsonObject event = (body != null ? body.copy() : new JsonObject())
                .put("timestamp", Instant.now().toString());

        eventsPublished.incrementAndGet();
        vertx.eventBus().publish(ACTIVITY_CHANNEL, event);

        sendJson(ctx, 202, new JsonObject()
                .put("accepted", true)
                .put("event", event));
    }

    private void handleSseStream(RoutingContext ctx) {
        HttpServerResponse response = ctx.response();
        response.setChunked(true);
        response.putHeader("Content-Type", "text/event-stream");
        response.putHeader("Cache-Control", "no-cache");
        response.putHeader("Connection", "keep-alive");

        activeSseClients.incrementAndGet();
        response.write("event: connected\ndata: {\"status\":\"subscribed\"}\n\n");

        MessageConsumer<JsonObject> consumer = vertx.eventBus().consumer(ACTIVITY_CHANNEL, msg -> {
            if (!response.closed()) {
                response.write("event: activity\ndata: " + msg.body().encode() + "\n\n");
            }
        });

        long heartbeatTimerId = vertx.setPeriodic(HEARTBEAT_INTERVAL_MS, id -> {
            if (!response.closed()) {
                response.write(": heartbeat\n\n");
            }
        });

        response.closeHandler(v -> {
            vertx.cancelTimer(heartbeatTimerId);
            consumer.unregister();
            activeSseClients.decrementAndGet();
        });
    }

    private void sendJson(RoutingContext ctx, int statusCode, JsonObject body) {
        ctx.response()
                .setStatusCode(statusCode)
                .putHeader("Content-Type", "application/json")
                .end(body.encode());
    }
}
