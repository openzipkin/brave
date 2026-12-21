# brave-instrumentation-jaxrs3-jakarta

Client-side tracing for Jakarta REST 3.x. Register the filter with a client or
web target before making requests.

```java
import brave.jakarta.jaxrs3.TracingClientFilter;

Client client = ClientBuilder.newBuilder()
  .register(TracingClientFilter.create(httpTracing))
  .build();
```

The filter propagates trace context to outgoing requests and records the
response as a client span. Jakarta REST response filters do not receive
transport failures, so these failures cannot be recorded by the filter.
