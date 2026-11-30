package com.proyecto.servicios.service.Impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.proyecto.servicios.client.PuntoRedClient;
import com.proyecto.servicios.entity.gestopago.Producto;
import com.proyecto.servicios.model.ProductListResponse;
import com.proyecto.servicios.repositorys.gestopago.ProductoRepository;
import com.proyecto.servicios.service.PuntoRedIntegrationException;
import com.proyecto.servicios.service.PuntoRedProductService;
import feign.FeignException;
import feign.RetryableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@Slf4j
public class PuntoRedProductServiceImpl implements PuntoRedProductService {

    private static final String PRODUCT_CATALOG_KEY = "puntored:catalogo:productos";

    private final PuntoRedClient puntoRedClient;
    private final ProductoRepository productoRepository;
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public PuntoRedProductServiceImpl(PuntoRedClient puntoRedClient,
                                      ProductoRepository productoRepository,
                                      RedisTemplate<String, String> redisTemplate,
                                      ObjectMapper objectMapper) {
        this.puntoRedClient = puntoRedClient;
        this.productoRepository = productoRepository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public ProductListResponse getProductList() {
        log.info("Iniciando invocacion de lista de productos PuntoRed");

        try {
            ProductListResponse cachedResponse = readFromRedis();
            if (cachedResponse != null && hasProducts(cachedResponse)) {
                log.info("Catalogo de productos obtenido desde Redis (sanitizado)");
                return sanitizarProductListResponse(cachedResponse);
            }
            if (cachedResponse != null) {
                log.warn("La respuesta almacenada en Redis no contiene productos; se consultara el catalogo vigente");
            }

            List<Producto> storedProducts = productoRepository.findAll();
            if (!storedProducts.isEmpty()) {
                boolean huboCambios = false;
                for (Producto p : storedProducts) {
                    if (p.getLeyenda() == null || p.getLeyenda().isBlank() || p.getLeyenda().equalsIgnoreCase("null")) {
                        p.setLeyenda(resolverLeyenda(null, p.getServicio(), p.getProducto()));
                        huboCambios = true;
                    }
                }
                if (huboCambios) {
                    productoRepository.saveAll(storedProducts);
                    log.info("Leyendas enriquecidas y actualizadas en PostgreSQL para {} productos", storedProducts.size());
                }
                ProductListResponse databaseResponse = responseFromProducts(storedProducts);
                writeToRedis(databaseResponse);
                log.info("Catalogo de productos obtenido desde PostgreSQL");
                return databaseResponse;
            }

            ProductListResponse externalResponse = fetchFromPuntoRed();
            externalResponse = sanitizarProductListResponse(externalResponse);
            saveCatalog(externalResponse);
            writeToRedis(externalResponse);
            return externalResponse;
        } catch (IllegalStateException exception) {
            log.error("No fue posible obtener el token de PuntoRed", exception);
            throw new PuntoRedIntegrationException(
                "No fue posible autenticar contra PuntoRed. Configura PUNTORED_API_TOKEN o verifica las credenciales de GestoPago",
                exception);
        } catch (FeignException.Unauthorized | FeignException.Forbidden exception) {
            log.error("PuntoRed rechazo la autenticacion al consultar productos. status={}", exception.status());
            throw new PuntoRedIntegrationException(
                "PuntoRed rechazo la autenticacion (HTTP " + exception.status()
                    + "). Verifica PUNTORED_API_TOKEN y PUNTORED_API_KEY",
                exception);
        } catch (RetryableException exception) {
            log.error("Timeout o error de comunicacion al invocar lista de productos PuntoRed");
            throw new PuntoRedIntegrationException("PuntoRed no respondio dentro del tiempo esperado", exception);
        } catch (FeignException exception) {
            log.error("PuntoRed devolvio un error HTTP status={}", exception.status());
            throw new PuntoRedIntegrationException("PuntoRed devolvio una respuesta no exitosa", exception);
        } finally {
            // Cierra el flujo de logs para la operacion.
            log.info("Finalizo invocacion de lista de productos PuntoRed");
        }
    }

    @Scheduled(cron = "0 0 6 * * *", zone = "America/Mexico_City")
    @Transactional
    public void actualizarCatalogo() {
        log.info("Iniciando actualizacion programada del catalogo PuntoRed");
        try {
            ProductListResponse response = fetchFromPuntoRed();
            saveCatalog(response);
            writeToRedis(response);
            log.info("Catalogo PuntoRed actualizado correctamente");
        } catch (PuntoRedIntegrationException exception) {
            log.error("No fue posible actualizar el catalogo PuntoRed", exception);
        }
    }

    private ProductListResponse fetchFromPuntoRed() {
        try {
            ResponseEntity<String> response = puntoRedClient.getProductList();
            String content = response.getBody();
            if (!response.getStatusCode().is2xxSuccessful() || content == null) {
                throw new PuntoRedIntegrationException("PuntoRed devolvio una respuesta no exitosa");
            }
            return new ProductListResponse(content, response.getHeaders().getFirst("Content-Type"));
        } catch (FeignException.Unauthorized | FeignException.Forbidden exception) {
            throw new PuntoRedIntegrationException(
                    "PuntoRed rechazo la autenticacion (HTTP " + exception.status() + ")", exception);
        } catch (RetryableException exception) {
            throw new PuntoRedIntegrationException("PuntoRed no respondio dentro del tiempo esperado", exception);
        } catch (FeignException exception) {
            throw new PuntoRedIntegrationException("PuntoRed devolvio una respuesta no exitosa", exception);
        }
    }

    private ProductListResponse readFromRedis() {
        try {
            String cachedValue = redisTemplate.opsForValue().get(PRODUCT_CATALOG_KEY);
            if (cachedValue == null || cachedValue.isBlank()) {
                return null;
            }
            JsonNode cachedResponse = objectMapper.readTree(cachedValue);
            return new ProductListResponse(
                    cachedResponse.path("content"),
                    cachedResponse.path("contentType").asText("application/json"));
        } catch (Exception exception) {
            log.warn("Redis no disponible; se intentara leer el catalogo desde PostgreSQL");
            return null;
        }
    }

    private void writeToRedis(ProductListResponse response) {
        try {
            redisTemplate.opsForValue().set(PRODUCT_CATALOG_KEY, objectMapper.writeValueAsString(response));
        } catch (Exception exception) {
            log.warn("No fue posible guardar el catalogo en Redis");
        }
    }

    private void saveCatalog(ProductListResponse response) {
        JsonNode productsNode = response.getContent().path("RESPONSE").path("PRODUCTOS").path("producto");
        List<Producto> products = new ArrayList<>();
        if (productsNode.isArray()) {
            productsNode.forEach(productNode -> products.add(toEntity(productNode)));
        } else if (!productsNode.isMissingNode() && !productsNode.isNull()) {
            products.add(toEntity(productsNode));
        }
        if (products.isEmpty()) {
            throw new PuntoRedIntegrationException(
                    "PuntoRed devolvio una respuesta sin productos. Se conserva el catalogo existente; verifica la autorizacion del proveedor.");
        }
        productoRepository.deleteAllInBatch();
        productoRepository.saveAll(products);
    }

    private boolean hasProducts(ProductListResponse response) {
        JsonNode productsNode = response.getContent().path("RESPONSE").path("PRODUCTOS").path("producto");
        return productsNode.isArray() ? !productsNode.isEmpty()
                : !productsNode.isMissingNode() && !productsNode.isNull();
    }

    private Producto toEntity(JsonNode node) {
        Producto product = new Producto();
        product.setServicio(text(node, "servicio"));
        product.setProducto(text(node, "producto"));
        product.setIdServicio(integer(node, "idServicio"));
        product.setIdProducto(integer(node, "idProducto"));
        product.setIdCatTipoServicio(integer(node, "idCatTipoServicio"));
        product.setTipoFront(text(node, "tipoFront"));
        product.setPrecio(decimal(node, "precio"));
        product.setShowAyuda(booleanValue(node, "showAyuda"));
        product.setTipoReferencia(text(node, "tipoReferencia"));
        product.setHasDigitoVerificador(booleanValue(node, "hasDigitoVerificador"));
        product.setLeyenda(resolverLeyenda(text(node, "leyenda"), product.getServicio(), product.getProducto()));
        return product;
    }

    private ProductListResponse responseFromProducts(List<Producto> products) {
        ObjectNode responseNode = objectMapper.createObjectNode();
        ObjectNode response = responseNode.putObject("RESPONSE");
        ArrayNode productArray = response.putObject("PRODUCTOS").putArray("producto");
        products.forEach(product -> {
            ObjectNode node = productArray.addObject();
            node.put("servicio", product.getServicio());
            node.put("producto", product.getProducto());
            node.put("idServicio", product.getIdServicio());
            node.put("idProducto", product.getIdProducto());
            node.put("idCatTipoServicio", product.getIdCatTipoServicio());
            node.put("tipoFront", product.getTipoFront());
            node.put("precio", product.getPrecio());
            node.put("showAyuda", product.getShowAyuda());
            node.put("tipoReferencia", product.getTipoReferencia());
            node.put("hasDigitoVerificador", product.getHasDigitoVerificador());
            String leyenda = resolverLeyenda(product.getLeyenda(), product.getServicio(), product.getProducto());
            node.put("leyenda", leyenda);
        });
        return new ProductListResponse(responseNode, "application/json");
    }

    public static String resolverLeyenda(String leyendaActual, String servicio, String producto) {
        if (leyendaActual != null && !leyendaActual.isBlank() && !leyendaActual.equalsIgnoreCase("null")) {
            if (!leyendaActual.toLowerCase(Locale.ROOT).contains("aclaraci") && !leyendaActual.toLowerCase(Locale.ROOT).contains("reclamo")) {
                return leyendaActual + ". Para aclaraciones o reclamos comuníquese al centro de atención a clientes del proveedor o al soporte oficial de GestoPago (800-GESTOPAGO).";
            }
            return leyendaActual;
        }

        String srv = (servicio != null) ? servicio.trim() : "";
        String srvUpper = srv.toUpperCase(Locale.ROOT);
        String prod = (producto != null) ? producto.trim() : "";
        String prodUpper = prod.toUpperCase(Locale.ROOT);

        if (srvUpper.contains("CFE") || prodUpper.contains("CFE") || prodUpper.contains("LUZ")) {
            return "Para cualquier duda, aclaración o reclamo sobre su servicio de energía eléctrica comuníquese directamente a CFE al 071 o al soporte oficial de GestoPago (800-GESTOPAGO).";
        }
        if (srvUpper.contains("TELCEL") || prodUpper.contains("TELCEL") || prodUpper.contains("AMIGO")) {
            return "Para cualquier duda, aclaración o reclamo sobre su recarga o paquete Telcel comuníquese al *264 desde su línea, al 800-022-8352 o al soporte oficial de GestoPago (800-GESTOPAGO).";
        }
        if (srvUpper.contains("TELMEX") || prodUpper.contains("TELMEX") || prodUpper.contains("INFINITUM")) {
            return "Para cualquier duda, aclaración o reclamo sobre su servicio Infinitum/Telmex comuníquese al 800-123-2222 o al soporte oficial de GestoPago (800-GESTOPAGO).";
        }
        if (srvUpper.contains("MOVISTAR") || prodUpper.contains("MOVISTAR")) {
            return "Para cualquier duda, aclaración o reclamo sobre su línea Movistar comuníquese al *611 o al soporte oficial de GestoPago (800-GESTOPAGO).";
        }
        if (srvUpper.contains("AT&T") || srvUpper.contains("ATT") || srvUpper.contains("UNEFON") || prodUpper.contains("AT&T") || prodUpper.contains("UNEFON")) {
            return "Para cualquier duda, aclaración o reclamo sobre su servicio AT&T/Unefon comuníquese al *611, al 800-1010-288 o al soporte oficial de GestoPago (800-GESTOPAGO).";
        }
        if (srvUpper.contains("SKY") || srvUpper.contains("VETV") || prodUpper.contains("SKY") || prodUpper.contains("VETV")) {
            return "Para cualquier duda, aclaración o reclamo sobre su suscripción de televisión comuníquese al 55-5169-0000 o al soporte oficial de GestoPago (800-GESTOPAGO).";
        }
        if (srvUpper.contains("AGUA") || srvUpper.contains("SIAPA") || srvUpper.contains("SACMEX") || prodUpper.contains("AGUA")) {
            return "Para cualquier duda, aclaración o reclamo sobre su pago de agua potable comuníquese al centro de atención a usuarios del organismo operador o al soporte de GestoPago (800-GESTOPAGO).";
        }
        if (srvUpper.contains("GAS") || prodUpper.contains("GAS") || srvUpper.contains("NATURGY")) {
            return "Para cualquier duda, aclaración o reclamo sobre su suministro o pago de gas comuníquese al centro de atención a clientes del proveedor o al soporte de GestoPago (800-GESTOPAGO).";
        }
        if (srvUpper.contains("TAG") || srvUpper.contains("PASE") || srvUpper.contains("IAVE") || srvUpper.contains("TELEVIA") || prodUpper.contains("TAG")) {
            return "Para cualquier duda, aclaración o reclamo sobre su recarga de telepeaje comuníquese al centro de atención de autopistas o al soporte oficial de GestoPago (800-GESTOPAGO).";
        }
        if (srvUpper.contains("INBURSA") || prodUpper.contains("INBURSA")) {
            return "Para cualquier duda, aclaración o reclamo sobre su crédito o póliza comuníquese al 800-909-0000 o al soporte oficial de GestoPago (800-GESTOPAGO).";
        }

        String nombreVisible = !srv.isEmpty() ? srv : (!prod.isEmpty() ? prod : "de catálogo");
        String detalleProd = (!prod.isEmpty() && !prod.equalsIgnoreCase(srv)) ? " (" + prod + ")" : "";
        return "Para cualquier duda, aclaración o reclamo sobre su servicio " + nombreVisible + detalleProd + ", comuníquese directamente al centro de atención a clientes del proveedor o al soporte oficial de GestoPago al 800-GESTOPAGO.";
    }

    private ProductListResponse sanitizarProductListResponse(ProductListResponse response) {
        if (response == null || response.getContent() == null) return response;
        try {
            JsonNode root = response.getContent();
            JsonNode prodNode = root.path("RESPONSE").path("PRODUCTOS").path("producto");
            if (prodNode.isArray()) {
                for (JsonNode item : prodNode) {
                    if (item instanceof ObjectNode obj) {
                        String ley = text(obj, "leyenda");
                        String srv = text(obj, "servicio");
                        String prd = text(obj, "producto");
                        obj.put("leyenda", resolverLeyenda(ley, srv, prd));
                    }
                }
            } else if (prodNode instanceof ObjectNode obj) {
                String ley = text(obj, "leyenda");
                String srv = text(obj, "servicio");
                String prd = text(obj, "producto");
                obj.put("leyenda", resolverLeyenda(ley, srv, prd));
            }
            return new ProductListResponse(root, response.getContentType());
        } catch (Exception ex) {
            log.warn("No fue posible sanitizar leyendas en ProductListResponse: {}", ex.getMessage());
            return response;
        }
    }

    private String text(JsonNode node, String field) {
        return node.path(field).isMissingNode() ? null : node.path(field).asText();
    }

    private Integer integer(JsonNode node, String field) {
        return node.path(field).isNumber() ? node.path(field).asInt() : null;
    }

    private BigDecimal decimal(JsonNode node, String field) {
        return node.path(field).isNumber() ? node.path(field).decimalValue() : null;
    }

    private Boolean booleanValue(JsonNode node, String field) {
        return node.path(field).isBoolean() ? node.path(field).asBoolean() : null;
    }
}
