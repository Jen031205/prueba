package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.EliminaPersonaRequest;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.PersonaResponse;
import com.proyecto.servicios.model.PersonasRequest;
import com.proyecto.servicios.service.PersonaService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PersonaControllerTest {

    @Mock
    private PersonaService personaService;

    @InjectMocks
    private PersonaController controller;

    @Test
    void testCrearUser() {
        PersonasRequest req = new PersonasRequest();
        PersonaResponse resp = new PersonaResponse();
        resp.setCodigo(1);
        when(personaService.creaPersona(req)).thenReturn(resp);

        ResponseEntity<GenericResponse> entity = controller.crearUser(req);
        assertEquals(HttpStatus.OK, entity.getStatusCode());
        assertEquals(1, entity.getBody().getCodigo());
    }

    @Test
    void testActualizarUser() {
        PersonasRequest req = new PersonasRequest();
        GenericResponse resp = new GenericResponse();
        resp.setCodigo(0);
        when(personaService.actualizaPersona(req)).thenReturn(resp);

        ResponseEntity<GenericResponse> entity = controller.actualizUser(req);
        assertEquals(HttpStatus.OK, entity.getStatusCode());
        assertEquals(0, entity.getBody().getCodigo());
    }

    @Test
    void testEliminarUser() {
        EliminaPersonaRequest req = new EliminaPersonaRequest();
        GenericResponse resp = new GenericResponse();
        resp.setCodigo(0);
        when(personaService.eliminaPersona(req)).thenReturn(resp);

        ResponseEntity<GenericResponse> entity = controller.actualizUser(req);
        assertEquals(HttpStatus.OK, entity.getStatusCode());
        assertEquals(0, entity.getBody().getCodigo());
    }
}

