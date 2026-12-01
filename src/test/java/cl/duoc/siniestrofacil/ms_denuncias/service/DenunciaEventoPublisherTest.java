package cl.duoc.siniestrofacil.ms_denuncias.service;

import cl.duoc.siniestrofacil.ms_denuncias.model.Denuncia;
import cl.duoc.siniestrofacil.ms_denuncias.model.EstadoDenuncia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DenunciaEventoPublisherTest {

    private static final String COLA_URL = "https://sqs.us-east-1.amazonaws.com/000000000000/siniestrofacil-asignaciones-dev";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private SqsClient sqsClient;
    private Denuncia denuncia;

    @BeforeEach
    void setUp() {
        sqsClient = mock(SqsClient.class);

        denuncia = new Denuncia();
        denuncia.setId(1L);
        denuncia.setFolio("A1B2C3D4");
        denuncia.setRutAsegurado("19123456-7");
        denuncia.setPatenteVehiculo("ABCD12");
        denuncia.setDescripcion("Choque por alcance");
        denuncia.setComuna("Providencia");
        denuncia.setEstado(EstadoDenuncia.PENDIENTE_ASIGNACION);
        denuncia.setFechaRegistro(LocalDateTime.of(2026, 11, 28, 12, 0));
    }

    @Test
    void publicaElEventoConElFormatoQueEsperaMsTalleres() {
        when(sqsClient.sendMessage(any(SendMessageRequest.class)))
                .thenReturn(SendMessageResponse.builder().messageId("msg-1").build());
        DenunciaEventoPublisher publisher = new DenunciaEventoPublisher(Optional.of(sqsClient), jsonMapper, COLA_URL);

        boolean publicado = publisher.publicarDenunciaRegistrada(denuncia);

        ArgumentCaptor<SendMessageRequest> captor = ArgumentCaptor.forClass(SendMessageRequest.class);
        verify(sqsClient).sendMessage(captor.capture());
        assertTrue(publicado);
        assertEquals(COLA_URL, captor.getValue().queueUrl());

        JsonNode cuerpo = jsonMapper.readTree(captor.getValue().messageBody());
        assertEquals("DENUNCIA_REGISTRADA", cuerpo.get("tipo").asString());
        assertEquals("A1B2C3D4", cuerpo.get("folio").asString());
        assertEquals("19123456-7", cuerpo.get("rutAsegurado").asString());
        assertEquals("ABCD12", cuerpo.get("patenteVehiculo").asString());
        assertEquals("Choque por alcance", cuerpo.get("descripcion").asString());
        assertEquals("Providencia", cuerpo.get("comuna").asString());
        assertEquals("2026-11-28T12:00", cuerpo.get("fechaRegistro").asString());
    }

    @Test
    void sinColaConfiguradaNoPublica() {
        DenunciaEventoPublisher publisher = new DenunciaEventoPublisher(Optional.empty(), jsonMapper, "");

        assertFalse(publisher.publicarDenunciaRegistrada(denuncia));
    }

    @Test
    void unErrorDeSqsNoInterrumpeElRegistro() {
        when(sqsClient.sendMessage(any(SendMessageRequest.class)))
                .thenThrow(SdkClientException.create("sin conexion"));
        DenunciaEventoPublisher publisher = new DenunciaEventoPublisher(Optional.of(sqsClient), jsonMapper, COLA_URL);

        assertFalse(publisher.publicarDenunciaRegistrada(denuncia));
    }
}
