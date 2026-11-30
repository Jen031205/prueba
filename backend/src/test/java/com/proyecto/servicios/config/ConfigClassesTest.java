package com.proyecto.servicios.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.proyecto.servicios.client.GestoPagoAuthClient;
import com.proyecto.servicios.model.gestopago.GestoPagoAuthResponse;
import feign.Request;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import io.swagger.v3.oas.models.OpenAPI;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ConfigClassesTest {

    @Test
    void testPuntoRedProperties() {
        PuntoRedProperties props = new PuntoRedProperties("http://base.url", "token123", "apiKey123", 4000, 8000);
        assertEquals("http://base.url", props.getBaseUrl());
        assertEquals("token123", props.getToken());
        assertEquals("apiKey123", props.getApiKey());
        assertEquals(4000, props.getConnectTimeoutMs());
        assertEquals(8000, props.getReadTimeoutMs());
    }

    @Test
    void testPuntoRedFeignConfig() {
        PuntoRedFeignConfig feignConfig = new PuntoRedFeignConfig();
        PuntoRedProperties props = new PuntoRedProperties("http://base.url", "token123", "apiKey123", 5000, 10000);

        PuntoRedTokenProvider tokenProvider = mock(PuntoRedTokenProvider.class);
        when(tokenProvider.getBearerToken()).thenReturn("Bearer token123");

        RequestInterceptor interceptor = feignConfig.puntoRedAuthenticationInterceptor(tokenProvider, props);
        RequestTemplate template = new RequestTemplate();
        interceptor.apply(template);

        Map<String, Collection<String>> headers = template.headers();
        assertTrue(headers.containsKey("Authorization"));
        assertTrue(headers.containsKey("X-API-Key"));

        // Sin api key
        PuntoRedProperties propsSinKey = new PuntoRedProperties("http://base.url", "token123", "", 5000, 10000);
        RequestInterceptor interceptorSinKey = feignConfig.puntoRedAuthenticationInterceptor(tokenProvider, propsSinKey);
        RequestTemplate template2 = new RequestTemplate();
        interceptorSinKey.apply(template2);
        assertFalse(template2.headers().containsKey("X-API-Key"));

        Request.Options options = feignConfig.puntoRedRequestOptions(props);
        assertNotNull(options);
    }

    @Test
    void testPuntoRedTokenProvider() {
        PuntoRedProperties propsConToken = new PuntoRedProperties("http://base.url", "tokenDirecto", "key", 5000, 10000);
        PuntoRedTokenProvider provider = new PuntoRedTokenProvider(propsConToken);

        assertEquals("Bearer tokenDirecto", provider.getBearerToken());

        // Proveedor con client simulado
        PuntoRedProperties propsVacio = new PuntoRedProperties("http://base.url", "", "key", 5000, 10000);
        PuntoRedTokenProvider providerClient = new PuntoRedTokenProvider(propsVacio);
        GestoPagoAuthClient authClient = mock(GestoPagoAuthClient.class);
        ReflectionTestUtils.setField(providerClient, "gestoPagoAuthClient", authClient);

        GestoPagoAuthResponse authResponse = new GestoPagoAuthResponse();
        authResponse.setToken("tokenDesdeGestoPago");
        when(authClient.authenticate(anyInt(), anyString(), anyString())).thenReturn(authResponse);

        assertEquals("Bearer tokenDesdeGestoPago", providerClient.getBearerToken());

        // Error cuando cliente es null
        PuntoRedTokenProvider providerNullClient = new PuntoRedTokenProvider(propsVacio);
        assertThrows(IllegalStateException.class, providerNullClient::getBearerToken);

        // Error cuando respuesta o token es null
        PuntoRedTokenProvider providerErrorToken = new PuntoRedTokenProvider(propsVacio);
        ReflectionTestUtils.setField(providerErrorToken, "gestoPagoAuthClient", authClient);
        when(authClient.authenticate(anyInt(), anyString(), anyString())).thenReturn(new GestoPagoAuthResponse());
        assertThrows(IllegalStateException.class, providerErrorToken::getBearerToken);
    }

    @Test
    void testOpenApi() {
        OpenApi openApiConfig = new OpenApi();
        OpenAPI openAPI = openApiConfig.openAPI();
        assertNotNull(openAPI);
        assertNotNull(openAPI.getServers());
        assertEquals(2, openAPI.getServers().size());
    }

    @Test
    void testRedisConfig() {
        RedisConfig redisConfig = new RedisConfig();
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        RedisTemplate<String, String> template = redisConfig.redisTemplate(connectionFactory);
        assertNotNull(template);
    }

    @Test
    void testStrictBigDecimalDeserializer() throws IOException {
        StrictBigDecimalDeserializer deserializer = new StrictBigDecimalDeserializer();
        JsonParser parser = mock(JsonParser.class);
        DeserializationContext context = mock(DeserializationContext.class);

        // Caso exitoso
        when(parser.currentToken()).thenReturn(JsonToken.VALUE_STRING);
        when(parser.getText()).thenReturn("150.50");
        BigDecimal result = deserializer.deserialize(parser, context);
        assertEquals(new BigDecimal("150.50"), result);

        // Caso no string
        when(parser.currentToken()).thenReturn(JsonToken.VALUE_NUMBER_INT);
        when(parser.currentName()).thenReturn("monto");
        assertThrows(IllegalArgumentException.class, () -> deserializer.deserialize(parser, context));

        // Caso string con formato no numérico
        when(parser.currentToken()).thenReturn(JsonToken.VALUE_STRING);
        when(parser.getText()).thenReturn("abc");
        assertThrows(IllegalArgumentException.class, () -> deserializer.deserialize(parser, context));
    }

    @Test
    void testStrictIntegerDeserializer() throws IOException {
        StrictIntegerDeserializer deserializer = new StrictIntegerDeserializer();
        JsonParser parser = mock(JsonParser.class);
        DeserializationContext context = mock(DeserializationContext.class);

        // Caso string válido
        when(parser.currentToken()).thenReturn(JsonToken.VALUE_STRING);
        when(parser.getText()).thenReturn("42");
        assertEquals(42, deserializer.deserialize(parser, context));

        // Caso int nativo
        when(parser.currentToken()).thenReturn(JsonToken.VALUE_NUMBER_INT);
        when(parser.getIntValue()).thenReturn(99);
        assertEquals(99, deserializer.deserialize(parser, context));

        // Caso string inválido
        when(parser.currentToken()).thenReturn(JsonToken.VALUE_STRING);
        when(parser.getText()).thenReturn("invalido");
        assertThrows(IllegalArgumentException.class, () -> deserializer.deserialize(parser, context));

        // Caso token incompatible
        when(parser.currentToken()).thenReturn(JsonToken.VALUE_FALSE);
        when(parser.currentName()).thenReturn("edad");
        assertThrows(IllegalArgumentException.class, () -> deserializer.deserialize(parser, context));
    }

    @Test
    void testStrictStringDeserializer() throws IOException {
        StrictStringDeserializer deserializer = new StrictStringDeserializer();
        JsonParser parser = mock(JsonParser.class);
        DeserializationContext context = mock(DeserializationContext.class);

        // Caso string válido
        when(parser.currentToken()).thenReturn(JsonToken.VALUE_STRING);
        when(parser.getText()).thenReturn("Hola mundo");
        assertEquals("Hola mundo", deserializer.deserialize(parser, context));

        // Caso no string
        when(parser.currentToken()).thenReturn(JsonToken.VALUE_NUMBER_INT);
        when(parser.currentName()).thenReturn("nombre");
        assertThrows(IllegalArgumentException.class, () -> deserializer.deserialize(parser, context));
    }

    @Test
    void testConfigDB() {
        ConfigDB configDB = new ConfigDB();
        Environment env = mock(Environment.class);
        ReflectionTestUtils.setField(configDB, "env", env);

        when(env.getProperty(eq("spring.datasource.url"), anyString())).thenReturn("jdbc:postgresql://localhost:5434/prueba");
        when(env.getProperty(eq("spring.datasource.password"), anyString())).thenReturn("cloe_123");
        when(env.getProperty(eq("spring.datasource.username"), anyString())).thenReturn("postgres");
        when(env.getProperty(eq("spring.datasource.hikari.maximum-pool-size"), eq(Integer.class), anyInt())).thenReturn(10);
        when(env.getProperty(eq("spring.datasource.hikari.minimum-idle"), eq(Integer.class), anyInt())).thenReturn(2);
        when(env.getProperty(eq("spring.datasource.hikari.connection-timeout"), eq(Long.class), anyLong())).thenReturn(10000L);
        when(env.getProperty(eq("spring.datasource.hikari.max-lifetime"), eq(Long.class), anyLong())).thenReturn(100000L);
        when(env.getProperty(eq("spring.datasource.hikari.idle-timeout"), eq(Long.class), anyLong())).thenReturn(100000L);

        DataSource ds = configDB.sfDatasource();
        assertNotNull(ds);

        var emFactory = configDB.sfEntityManagerFactory();
        assertNotNull(emFactory);

        EntityManagerFactory emfMock = mock(EntityManagerFactory.class);
        var txManager = configDB.sfTransactionManager(emfMock);
        assertNotNull(txManager);
    }
}
