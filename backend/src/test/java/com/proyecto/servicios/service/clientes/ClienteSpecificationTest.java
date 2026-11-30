package com.proyecto.servicios.service.clientes;

import com.proyecto.servicios.entity.sf.clientes.Cliente;
import com.proyecto.servicios.model.clientes.ClienteBusquedaRequest;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ClienteSpecificationTest {

    @Test
    void testConFiltrosCompletos() {
        ClienteBusquedaRequest request = new ClienteBusquedaRequest();
        request.setCurp("GALA900101MDFRNN09");
        request.setRfc("GALA900101ABC");
        request.setNombre("Ana");
        request.setCorreoElectronico("ana@test.com");
        request.setActivo(true);
        request.setDesde(LocalDate.of(2025, 1, 1));
        request.setHasta(LocalDate.of(2026, 12, 31));

        Root<Cliente> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Path path = mock(Path.class);
        Expression expr = mock(Expression.class);
        Predicate pred = mock(Predicate.class);

        when(root.get(anyString())).thenReturn(path);
        when(cb.upper(any())).thenReturn(expr);
        when(cb.lower(any())).thenReturn(expr);
        when(cb.like(any(), anyString())).thenReturn(pred);
        when(cb.equal(any(), any())).thenReturn(pred);
        when(cb.greaterThanOrEqualTo(any(), any(java.time.LocalDateTime.class))).thenReturn(pred);
        when(cb.lessThanOrEqualTo(any(), any(java.time.LocalDateTime.class))).thenReturn(pred);
        when(cb.or(any(Predicate[].class))).thenReturn(pred);
        when(cb.and(any(Predicate[].class))).thenReturn(pred);

        Specification<Cliente> spec = ClienteSpecification.conFiltros(request);
        Predicate result = spec.toPredicate(root, query, cb);
        assertNotNull(result);

        // Caso null
        Specification<Cliente> specNull = ClienteSpecification.conFiltros(null);
        specNull.toPredicate(root, query, cb);

        // Caso vacío
        Specification<Cliente> specVacio = ClienteSpecification.conFiltros(new ClienteBusquedaRequest());
        specVacio.toPredicate(root, query, cb);
    }
}

