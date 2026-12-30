/*
 * Copyright The OpenZipkin Authors
 * SPDX-License-Identifier: Apache-2.0
 */
package brave.mysql8;

import brave.Span;
import brave.Tracing;
import brave.test.TestSpanHandler;
import com.mysql.cj.interceptors.QueryInterceptor;
import com.mysql.cj.jdbc.JdbcConnection;
import com.mysql.cj.log.Log;
import java.sql.SQLException;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class TracingQueryInterceptorTest {
  @Mock JdbcConnection connection;
  @Mock Span span;
  @Mock Log log;
  String url = "jdbc:mysql://myhost:5555/mydatabase";

  @Test void parseServerIpAndPort_ipFromHost_portFromUrl() throws SQLException {
    setupAndReturnPropertiesForHost("1.2.3.4");

    TracingQueryInterceptor.parseServerIpAndPort(connection, span);

    verify(span).remoteServiceName("mysql");
    verify(span).remoteIpAndPort("1.2.3.4", 5555);
  }

  @Test void parseServerIpAndPort_serviceNameFromDatabaseName() throws SQLException {
    setupAndReturnPropertiesForHost("1.2.3.4");
    when(connection.getCatalog()).thenReturn("mydatabase");

    TracingQueryInterceptor.parseServerIpAndPort(connection, span);

    verify(span).remoteServiceName("mysql-mydatabase");
    verify(span).remoteIpAndPort("1.2.3.4", 5555);
  }

  @Test void parseServerIpAndPort_propertiesOverrideServiceName() throws SQLException {
    setupAndReturnPropertiesForHost("1.2.3.4").setProperty("zipkinServiceName", "foo");

    TracingQueryInterceptor.parseServerIpAndPort(connection, span);

    verify(span).remoteServiceName("foo");
    verify(span).remoteIpAndPort("1.2.3.4", 5555);
  }

  @Test void parseServerIpAndPort_emptyZipkinServiceNameIgnored() throws SQLException {
    setupAndReturnPropertiesForHost("1.2.3.4").setProperty("zipkinServiceName", "");

    TracingQueryInterceptor.parseServerIpAndPort(connection, span);

    verify(span).remoteServiceName("mysql");
    verify(span).remoteIpAndPort("1.2.3.4", 5555);
  }

  @Test void parseServerIpAndPort_doesntCrash() {
    when(connection.getURL()).thenThrow(new RuntimeException());

    TracingQueryInterceptor.parseServerIpAndPort(connection, span);

    verifyNoMoreInteractions(span);
  }

  @Test void includesSqlQueryByDefault() {
    assertQueryTracing(new Properties(), true);
  }

  @Test void includesSqlQueryWhenEnabled() {
    Properties properties = new Properties();
    properties.setProperty("zipkinIncludeSqlQuery", "true");
    assertQueryTracing(properties, true);
  }

  @Test void omitsSqlQueryWhenDisabled() {
    Properties properties = new Properties();
    properties.setProperty("zipkinIncludeSqlQuery", "false");
    assertQueryTracing(properties, false);
  }

  void assertQueryTracing(Properties properties, boolean includeSqlQuery) {
    TestSpanHandler spans = new TestSpanHandler();
    try (Tracing tracing = Tracing.newBuilder().addSpanHandler(spans).build()) {
      QueryInterceptor interceptor = new TracingQueryInterceptor().init(connection, properties, log);
      String sql = "select 'private'";
      interceptor.preProcess(() -> {
        if (!includeSqlQuery) throw new AssertionError("SQL should not be read");
        return sql;
      }, null);
      interceptor.postProcess(() -> sql, null, null, null);

      assertThat(spans.spans()).hasSize(1);
      assertThat(spans.get(0).name()).isEqualTo(includeSqlQuery ? "select" : "query");
      if (includeSqlQuery) {
        assertThat(spans.get(0).tags()).containsEntry("sql.query", sql);
      } else {
        assertThat(spans.get(0).tags()).doesNotContainKey("sql.query");
      }
    }
  }

  Properties setupAndReturnPropertiesForHost(String host) {
    when(connection.getURL()).thenReturn(url);
    Properties properties = new Properties();
    when(connection.getProperties()).thenReturn(properties);
    when(connection.getHost()).thenReturn(host);
    return properties;
  }
}
