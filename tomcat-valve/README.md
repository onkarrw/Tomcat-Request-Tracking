# Tomcat → RabbitMQ → mini-analytics (traffic from all webapps)

## Flow

1. **Tomcat** serves your WARs (e.g. MOAS at `http://host:8080/moas/...`).
2. A **Valve** runs **once per HTTP request**. After the response, it **publishes JSON** to **RabbitMQ** (same **exchange** and **routing key** as mini-analytics).
3. **mini-analytics** runs a **scheduled worker** that **`poll`s the queue** and persists **one message at a time** to PostgreSQL (`TOMCAT_HTTP` rows).

```
Browser  ──►  Tomcat :8080  /moas/...  ──►  your WAR
                    │
                    └── Valve (async) ──basicPublish──►  RabbitMQ  (analytics.events / events.ingest)
                                                          │
                                                          └── mini-analytics worker (poll) ──►  PostgreSQL
```

There is **no HTTP POST** from the valve to the Spring app for Tomcat traffic. You can disable the optional HTTP ingest endpoint (`analytics.internal-ingestion.enabled=false`) if you only use Rabbit from Tomcat.

## Tomcat version

| Tomcat | Servlet API | This JAR (default build) |
|--------|-------------|---------------------------|
| **9.x** | `javax.servlet` | **Default** — `mvn package` in `tomcat-valve/` (`tomcat.version` in `pom.xml`). |
| **10.x+** | Jakarta | Set `tomcat.version` to e.g. `10.1.34` and change `javax.servlet.*` → `jakarta.servlet.*` in `TomcatRequestTrackingValve.java`, then rebuild. |

## 1. mini-analytics: Rabbit + worker

In the main app `application.properties` (must match the valve):

- `analytics.rabbitmq.events-exchange` (e.g. `analytics.events`)
- `analytics.rabbitmq.events-routing-key` (e.g. `events.ingest`)
- `analytics.rabbitmq.events-queue` — queue bound to that exchange/key (declared by the app)

Start PostgreSQL, Redis, **RabbitMQ**, then mini-analytics.

## 2. Build the Valve JAR (shaded; includes RabbitMQ client)

```bash
cd tomcat-valve
mvn -q package
```

Copy **`tomcat-valve/target/analytics-tomcat-access-valve-1.0.0.jar`** into **`$CATALINA_HOME/lib/`** (or **`$CATALINA_BASE/lib/`**).

`mvn package` produces a **single fat JAR** (valve classes + `com.rabbitmq:amqp-client`). If you see `NoClassDefFoundError` for `com.rabbitmq.client.*`, you are using an old thin JAR or a stray copy without dependencies — remove it and deploy only this `target/...1.0.0.jar`.

## 3. Register the Valve in `server.xml`

Inside **`<Host ...>`**, add **before** your `<Context>` elements:

The `enabled` attribute is ignored — the valve is always on. You may omit it or leave `enabled="true"` in examples.

```xml
<Valve className="com.analytics.tomcat.TomcatRequestTrackingValve"
       enabled="true"
       rabbitHost="127.0.0.1"
       rabbitPort="5672"
       rabbitVirtualHost="/"
       rabbitUsername="guest"
       rabbitPassword="guest"
       rabbitExchange="analytics.events"
       rabbitRoutingKey="events.ingest"
       includeQueryString="false"/>
```

- **`rabbitExchange` / `rabbitRoutingKey`** — must match **`analytics.rabbitmq.events-exchange`** and **`analytics.rabbitmq.events-routing-key`** in mini-analytics.
- **`includeQueryString`** — `false` unless you need query strings (may contain secrets).

Restart Tomcat.

## 4. Optional HTTP ingest

If you still want **`POST /internal/ingest`** for tools or tests, set `analytics.internal-ingestion.enabled=true` in the app. Tomcat traffic does **not** require it when using this valve.

## Checklist

- [ ] RabbitMQ running; exchange/queue/binding match app + valve
- [ ] mini-analytics running (Rabbit-backed `EventQueue`)
- [ ] **`analytics-tomcat-access-valve-1.0.0.jar`** (from `mvn package`) in Tomcat **`lib/`**
- [ ] Valve **`rabbit*`** attributes match `application.properties`
- [ ] Hit a page on Tomcat, then check **`TOMCAT_HTTP`** in the analytics DB or **Insights**

## Security

Use strong RabbitMQ credentials and network isolation (not `guest` from remote hosts). Prefer TLS (`amqps`) for production — extend the valve if you need it (not enabled in the default build).
