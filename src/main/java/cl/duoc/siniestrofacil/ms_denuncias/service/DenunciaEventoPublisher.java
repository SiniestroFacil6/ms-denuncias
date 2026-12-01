package cl.duoc.siniestrofacil.ms_denuncias.service;

import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaRegistradaEvent;
import cl.duoc.siniestrofacil.ms_denuncias.model.Denuncia;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;

@Service
public class DenunciaEventoPublisher {

    public static final String TIPO_DENUNCIA_REGISTRADA = "DENUNCIA_REGISTRADA";

    private static final Logger log = LoggerFactory.getLogger(DenunciaEventoPublisher.class);

    private final Optional<SqsClient> sqsClient;
    private final JsonMapper jsonMapper;
    private final String colaUrl;

    public DenunciaEventoPublisher(Optional<SqsClient> sqsClient,
                                   JsonMapper jsonMapper,
                                   @Value("${aws.sqs.cola-url:}") String colaUrl) {
        this.sqsClient = sqsClient;
        this.jsonMapper = jsonMapper;
        this.colaUrl = colaUrl;
    }

    public boolean publicarDenunciaRegistrada(Denuncia denuncia) {
        if (sqsClient.isEmpty() || colaUrl == null || colaUrl.isBlank()) {
            log.info("Cola SQS no configurada: se omite el evento {} de la denuncia {}",
                    TIPO_DENUNCIA_REGISTRADA, denuncia.getFolio());
            return false;
        }

        DenunciaRegistradaEvent evento = new DenunciaRegistradaEvent(
                TIPO_DENUNCIA_REGISTRADA,
                denuncia.getFolio(),
                denuncia.getRutAsegurado(),
                denuncia.getPatenteVehiculo(),
                denuncia.getDescripcion(),
                denuncia.getComuna(),
                denuncia.getFechaRegistro() != null ? denuncia.getFechaRegistro().toString() : null);

        try {
            SendMessageResponse respuesta = sqsClient.get().sendMessage(SendMessageRequest.builder()
                    .queueUrl(colaUrl)
                    .messageBody(jsonMapper.writeValueAsString(evento))
                    .build());
            log.info("Evento {} publicado en SQS para la denuncia {} (messageId={})",
                    TIPO_DENUNCIA_REGISTRADA, denuncia.getFolio(), respuesta.messageId());
            return true;
        } catch (SdkException e) {
            log.error("No se pudo publicar en SQS el evento de la denuncia {}", denuncia.getFolio(), e);
            return false;
        }
    }
}
