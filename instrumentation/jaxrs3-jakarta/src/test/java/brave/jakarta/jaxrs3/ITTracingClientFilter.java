/*
 * Copyright The OpenZipkin Authors
 * SPDX-License-Identifier: Apache-2.0
 */
package brave.jakarta.jaxrs3;

import brave.test.http.ITHttpClient;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.core.MediaType;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Disabled;

class ITTracingClientFilter extends ITHttpClient<Client> {
  @Override protected Client newClient(int port) {
    return ClientBuilder.newBuilder()
      .register(TracingClientFilter.create(httpTracing))
      .connectTimeout(1, TimeUnit.SECONDS)
      .readTimeout(1, TimeUnit.SECONDS)
      .build();
  }

  @Override protected void closeClient(Client client) {
    client.close();
  }

  @Override protected void get(Client client, String path) {
    client.target(url(path)).request(MediaType.TEXT_PLAIN_TYPE).get(String.class);
  }

  @Override protected void options(Client client, String path) {
    try (jakarta.ws.rs.core.Response response =
        client.target(url(path)).request(MediaType.TEXT_PLAIN_TYPE).options()) {
      // Close the response after receiving it.
    }
  }

  @Override protected void post(Client client, String path, String body) {
    client.target(url(path)).request(MediaType.TEXT_PLAIN_TYPE).post(Entity.text(body), String.class);
  }

  @Override @Disabled("Jakarta REST response filters do not receive transport errors")
  protected void setsError_onTransportException() {
  }

  @Override @Disabled("Jakarta REST response filters do not receive transport errors")
  protected void spanHandlerSeesError() {
  }

  @Override @Disabled("The filter cannot observe redirects handled by the client")
  protected void redirect() {
  }

  @Override @Disabled("The filter does not expose the remote address")
  protected void reportsServerAddress() {
  }
}
