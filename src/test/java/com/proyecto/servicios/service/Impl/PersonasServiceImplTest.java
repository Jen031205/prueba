package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.sf.Personas;
import com.proyecto.servicios.model.EliminaPersonaRequest;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.PersonaResponse;
import com.proyecto.servicios.model.PersonasRequest;
import com.proyecto.servicios.repositorys.sf.PersonasRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PersonasServiceImplTest {

    @Mock
    private PersonasRepository personasRepository;

    @InjectMocks
    private PersonasServiceImpl personasService;

    @Test
    void testCreaPersona() {
        PersonasRequest request = new PersonasRequest();
        request.setNombre("Juan");
        request.setApellidoP("Perez");
        request.setApellidoMaterno("Lopez");

        when(personasRepository.save(any(Personas.class))).thenAnswer(i -> i.getArgument(0));

        PersonaResponse response = personasService.creaPersona(request);
        assertNotNull(response);
        assertEquals(1, response.getCodigo());
        assertEquals("Exito", response.getMensaje());
        verify(personasRepository).save(any(Personas.class));
    }

    @Test
    void testEliminaPersona() {
        EliminaPersonaRequest request = new EliminaPersonaRequest();
        request.setNombre("Juan");

        Personas p = new Personas();
        p.setNombre("Juan");

        when(personasRepository.findFirstByNombre("Juan")).thenReturn(Optional.of(p));
        GenericResponse respExito = personasService.eliminaPersona(request);
        assertEquals(0, respExito.getCodigo());
        verify(personasRepository).delete(p);

        when(personasRepository.findFirstByNombre("Inexistente")).thenReturn(Optional.empty());
        EliminaPersonaRequest reqNoExiste = new EliminaPersonaRequest();
        reqNoExiste.setNombre("Inexistente");
        GenericResponse respFalla = personasService.eliminaPersona(reqNoExiste);
        assertEquals(1, respFalla.getCodigo());
    }

    @Test
    void testActualizaPersona() {
        PersonasRequest request = new PersonasRequest();
        request.setNombre("Maria");
        request.setApellidoP("Gomez");
        request.setApellidoMaterno("Diaz");

        Personas p = new Personas();
        p.setNombre("Maria");

        when(personasRepository.findFirstByNombre("Maria")).thenReturn(Optional.of(p));
        GenericResponse resp = personasService.actualizaPersona(request);
        assertEquals(0, resp.getCodigo());
        verify(personasRepository).save(p);

        when(personasRepository.findFirstByNombre("Desconocido")).thenReturn(Optional.empty());
        PersonasRequest reqNoExiste = new PersonasRequest();
        reqNoExiste.setNombre("Desconocido");
        GenericResponse respFalla = personasService.actualizaPersona(reqNoExiste);
        assertEquals(1, respFalla.getCodigo());
    }
}

