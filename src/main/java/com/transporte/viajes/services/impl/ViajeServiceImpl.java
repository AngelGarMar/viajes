package com.transporte.viajes.services.impl;

import com.transporte.viajes.clients.*;
import com.transporte.viajes.configs.RabbitMQConfig;
import com.transporte.viajes.constants.Constants;
import com.transporte.viajes.dto.ViajeRequest;
import com.transporte.viajes.dto.ViajeResponse;
import com.transporte.viajes.entities.Boleto;
import com.transporte.viajes.entities.Pago;
import com.transporte.viajes.entities.Tipo;
import com.transporte.viajes.entities.Viaje;
import com.transporte.viajes.enums.PagoStatus;
import com.transporte.viajes.models.*;
import com.transporte.viajes.publishers.EventoPublisher;
import com.transporte.viajes.repositories.BoletoRepository;
import com.transporte.viajes.repositories.PagoRepository;
import com.transporte.viajes.repositories.TipoRepository;
import com.transporte.viajes.repositories.ViajeRepository;
import com.transporte.viajes.services.ViajeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
public class ViajeServiceImpl implements ViajeService {
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");
    private static final String NO_DISPONIBLE = "(no disponible)";

    @Autowired
    private ViajeRepository viajeRepository;
    @Autowired
    private TipoRepository tipoRepository;
    @Autowired
    private BoletoRepository boletoRepository;
    @Autowired
    private PagoRepository pagoRepository;

    @Value("${app.maintenance.createViaje}")
    private boolean createViaje;

    @Autowired
    private final ParaderosClient paraderosClient;
    @Autowired
    private final UsuarioClient usuarioClient;
    @Autowired
    private final ClienteClient clienteClient;
    @Autowired
    private final ConductorClient conductorClient;
    @Autowired
    private final GetParaderoClient getParaderoClient;

    private final EventoPublisher eventoPublisher;

    public ViajeServiceImpl(ParaderosClient paraderosClient, UsuarioClient usuarioClient, ClienteClient clienteClient,
                            ConductorClient conductorClient, GetParaderoClient getParaderoClient, EventoPublisher eventoPublisher) {
        this.paraderosClient = paraderosClient;
        this.usuarioClient = usuarioClient;
        this.clienteClient = clienteClient;
        this.conductorClient = conductorClient;
        this.getParaderoClient = getParaderoClient;
        this.eventoPublisher = eventoPublisher;
    }

    @Override
    @Transactional
    public ResponseService createViaje(ViajeRequest request) {
        log.info("se revisa si por configuración se puede crear el viaje");
        if (!createViaje) {
            log.info("no se puede crea el viaje");
            return new ResponseService(Constants.RESPONSE_TYPE_WARNING, Constants.CREATE_VIAJE_DISABLED, null);
        }
        log.info("se revisa que existan el el origen y destino"); // Mediante WebClient
        ParaderosRequest paraderosRequest = new ParaderosRequest();
        paraderosRequest.setOrigenId(request.getOrigenId());
        paraderosRequest.setDestinoId(request.getDestinoId());
        ResponseService responseParaderos = paraderosClient.existsParaderos(paraderosRequest);
        if (!responseParaderos.getResponseType().equals(Constants.RESPONSE_TYPE_SUCCESS)) {
            log.info("algún paradero no existe");
            return new ResponseService(Constants.RESPONSE_TYPE_ERROR, Constants.PARADEROS_UNKNOWN, null);
        }
        log.info("se revisa que el usuario exista");
        ResponseService responseUsuario = usuarioClient.getUser(request.getUsuarioId());
        if (!responseUsuario.getResponseType().equals(Constants.RESPONSE_TYPE_SUCCESS)) {
            log.info("el usuario no existe");
            return new ResponseService(Constants.RESPONSE_TYPE_ERROR, Constants.USER_UNKNOWN, null);
        }
        log.info("se revisa que el cliente exista");
        ResponseService responseCliente = clienteClient.getCliente(request.getClienteId());
        if (!responseCliente.getResponseType().equals(Constants.RESPONSE_TYPE_SUCCESS)) {
            log.info("el cliente no existe");
            return new ResponseService(Constants.RESPONSE_TYPE_ERROR, Constants.CLIENT_UNKNOWN, null);
        }
        ObjectMapper objectMapper = new ObjectMapper();
        Cliente cliente = objectMapper.convertValue(responseCliente.getData(), Cliente.class);
        log.info("se revisa que el conductor exista");
        ResponseService responseConductor = conductorClient.getConductor(request.getConductorId());
        if (!responseConductor.getResponseType().equals(Constants.RESPONSE_TYPE_SUCCESS)) {
            log.info("no existe el conductor");
            return new ResponseService(Constants.RESPONSE_TYPE_ERROR, Constants.DRIVER_UNKNOWN, null);
        }
        Conductor conductor = objectMapper.convertValue(responseConductor.getData(), Conductor.class);
        log.info("se revisa que el conductor tenga un vehículo activo");
        if (conductor.getVehiculo() == null || conductor.getVehiculo().getEstatus() != 1) {
            log.info("el conductor {} no tiene vehículo o está dado de baja", conductor.getId());
            return new ResponseService(Constants.RESPONSE_TYPE_ERROR, Constants.VEHICLE_INACTIVE, null);
        }
        log.info("se revisa que los lugares sean mayores o iguales a cero");
        if (request.getLugaresAdulto() < 0 || request.getLugaresMenor() < 0 || request.getLugaresPaqueteria() < 0 ||
        request.getLugaresAdultoMayor() < 0 || request.getLugaresCortesia() < 0) {
            log.info("existe un lugar con número negativo, no puede ser");
            return new ResponseService(Constants.RESPONSE_TYPE_ERROR, Constants.PLACES_INVALID, null);
        }
        int lugaresTotales = request.getLugaresAdulto() + request.getLugaresMenor() + request.getLugaresPaqueteria() +
                request.getLugaresAdultoMayor() + request.getLugaresCortesia();
        if (lugaresTotales <= 0) {
            log.info("la suma de los lugares es menor o igual a cero, no existen lugares a apartar");
            return new ResponseService(Constants.RESPONSE_TYPE_ERROR, Constants.PLACES_INVALID, null);
        }
        // Todo lo que puede responder ERROR se revisa ANTES del primer save: un return dentro de
        // @Transactional no hace rollback y dejaría el viaje guardado a medias (sin boletos ni pago).
        log.info("se revisa que existan los tipos de boleto y se calcula el costo");
        Map<Integer, Integer> lugaresPorTipo = new LinkedHashMap<>(); // el orden define la numeración de boletos
        lugaresPorTipo.put(Constants.TIPO_BOLETO_ADULTO, request.getLugaresAdulto());
        lugaresPorTipo.put(Constants.TIPO_BOLETO_MENOR, request.getLugaresMenor());
        lugaresPorTipo.put(Constants.TIPO_BOLETO_PAQUETERIA, request.getLugaresPaqueteria());
        lugaresPorTipo.put(Constants.TIPO_BOLETO_ADULTO_MAYOR, request.getLugaresAdultoMayor());
        lugaresPorTipo.put(Constants.TIPO_BOLETO_CORTESIA, request.getLugaresCortesia());
        Map<Integer, Tipo> tipos = new HashMap<>();
        BigDecimal pagoTotal = BigDecimal.ZERO;
        for (Map.Entry<Integer, Integer> lugares : lugaresPorTipo.entrySet()) {
            Optional<Tipo> tipoOptional = tipoRepository.findById(lugares.getKey());
            if (tipoOptional.isEmpty()) {
                log.info("no existe el tipo de boleto {}", lugares.getKey());
                return new ResponseService(Constants.RESPONSE_TYPE_ERROR, Constants.PLACE_TYPE_UNKNOWN, null);
            }
            Tipo tipo = tipoOptional.get();
            tipos.put(tipo.getId(), tipo);
            pagoTotal = pagoTotal.add(tipo.getCosto().multiply(BigDecimal.valueOf(lugares.getValue())));
        }
        // A partir de aquí ya no hay returns de error: si algo falla, la excepción hace rollback de todo.
        log.info("se comienza a guardar el viaje");
        Timestamp ahora = Timestamp.valueOf(LocalDateTime.now(ZoneId.of("America/Mexico_City")));
        Viaje viaje = Viaje.builder()
                .origenId(request.getOrigenId())
                .destinoId(request.getDestinoId())
                .lugares(lugaresTotales)
                .creado(ahora)
                .estatus(Constants.ESTATUS_ACTIVO)
                .usuarioId(request.getUsuarioId())
                .clienteId(request.getClienteId())
                .conductorId(request.getConductorId())
                .build();
        Viaje viajeSaved = viajeRepository.save(viaje);
        log.info("se comienzan a guardar los boletos");
        List<Boleto> boletos = new ArrayList<>(lugaresTotales);
        int numero = 0;
        for (Map.Entry<Integer, Integer> lugares : lugaresPorTipo.entrySet()) {
            Tipo tipo = tipos.get(lugares.getKey());
            for (int i = 0; i < lugares.getValue(); i++) {
                boletos.add(Boleto.builder()
                        .numero(++numero)
                        .creado(ahora)
                        .estatus(Constants.ESTATUS_ACTIVO)
                        .viaje(viajeSaved)
                        .tipo(tipo)
                        .build());
            }
        }
        boletoRepository.saveAll(boletos);
        log.info("se comienza a guardar el registro del pago, aun no autorizado");
        Pago pago = Pago.builder()
                .estatus(PagoStatus.CREADO)
                .creado(ahora)
                .costo(pagoTotal)
                .viaje(viajeSaved)
                .build();
        pagoRepository.save(pago);
        log.info("se regresa el viaje creado");
        ViajeResponse response = new ViajeResponse();
        response.setId(viajeSaved.getId());
        response.setOrigen(responseParaderos.getData().toString().split(";")[0]);
        response.setDestino(responseParaderos.getData().toString().split(";")[1]);
        response.setLugares(lugaresTotales);
        LocalDateTime dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(viajeSaved.getCreado().getTime()), ZoneId.systemDefault());
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");
        response.setCreado(dateTime.format(formatter));
        response.setCliente(cliente.getNombre() + " " + cliente.getApaterno() + " " + cliente.getAmaterno());
        response.setConductor(conductor.getNombre() + " " + conductor.getApaterno() + " " + conductor.getAmaterno());
        response.setEstatus(pago.getEstatus());
        response.setCosto(pagoTotal);
        log.info("se programa el aviso a pagos para cuando se confirme la transacción");
        var viajePago = new EventoPago(response.getId(), cliente.getId(), request.getUsuarioId(), response.getCosto(), PagoStatus.CREADO);
        eventoPublisher.publicarAlConfirmar(RabbitMQConfig.EXCHANGE_NAME, RabbitMQConfig.RK_VIAJE_CREADO, viajePago);
        log.info("se regresa la respuesta");
        return new ResponseService(Constants.RESPONSE_TYPE_SUCCESS, Constants.VIAJE_CREATED, response);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseService getAllViajes() {
        return listarViajes(null);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseService getAllViajesCreados() {
        return listarViajes(PagoStatus.CREADO);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseService getAllViajesConfirmados() {
        return listarViajes(PagoStatus.PAGO_CONFIRMADO);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseService getAllViajesCancelados() {
        return listarViajes(PagoStatus.CANCELADO);
    }

    /**
     * Arma el listado de viajes, opcionalmente filtrado por el estatus del pago (null = todos).
     * Antes se hacían 4 llamadas HTTP y 1 consulta de pago por cada viaje; ahora:
     * - el filtro y el pago se resuelven en una sola consulta (join fetch),
     * - los paraderos se piden una sola vez como catálogo,
     * - cada cliente y conductor distinto se consulta una sola vez.
     */
    private ResponseService listarViajes(PagoStatus estatus) {
        String etiqueta = estatus == null ? "todos" : estatus.name();
        log.info("se comienzan a extraer los viajes ({})", etiqueta);
        List<Viaje> viajes = estatus == null
                ? viajeRepository.findAllConPago()
                : viajeRepository.findAllConPagoPorEstatus(estatus);
        if (viajes.isEmpty()) {
            log.info("no existen viajes a mostrar ({})", etiqueta);
            return new ResponseService(Constants.RESPONSE_TYPE_SUCCESS, Constants.GET_TRAVELS, List.of());
        }
        ObjectMapper objectMapper = new ObjectMapper();
        Map<Integer, String> paraderos = obtenerParaderos(objectMapper);
        Map<Integer, String> clientes = new HashMap<>();
        Map<Integer, String> conductores = new HashMap<>();
        List<ViajeResponse> response = new ArrayList<>(viajes.size());
        for (Viaje viaje : viajes) {
            ViajeResponse viajeResponse = new ViajeResponse();
            viajeResponse.setId(viaje.getId());
            viajeResponse.setOrigen(paraderos.getOrDefault(viaje.getOrigenId(), NO_DISPONIBLE));
            viajeResponse.setDestino(paraderos.getOrDefault(viaje.getDestinoId(), NO_DISPONIBLE));
            viajeResponse.setLugares(viaje.getLugares());
            viajeResponse.setCreado(formatearFecha(viaje.getCreado()));
            viajeResponse.setCliente(clientes.computeIfAbsent(viaje.getClienteId(), id -> nombreCliente(id, objectMapper)));
            viajeResponse.setConductor(conductores.computeIfAbsent(viaje.getConductorId(), id -> nombreConductor(id, objectMapper)));
            Pago pago = viaje.getPago();
            if (pago != null) {
                viajeResponse.setEstatus(pago.getEstatus());
                viajeResponse.setCosto(pago.getCosto());
            }
            response.add(viajeResponse);
        }
        log.info("se regresan {} viajes ({}); consultas remotas: 1 paraderos, {} clientes, {} conductores",
                response.size(), etiqueta, clientes.size(), conductores.size());
        return new ResponseService(Constants.RESPONSE_TYPE_SUCCESS, Constants.GET_TRAVELS, response);
    }

    /** Catálogo de paraderos activos (id → nombre) en una sola llamada. */
    private Map<Integer, String> obtenerParaderos(ObjectMapper objectMapper) {
        Map<Integer, String> paraderos = new HashMap<>();
        ResponseService respuesta = getParaderoClient.getParaderos();
        if (respuesta != null && Constants.RESPONSE_TYPE_SUCCESS.equals(respuesta.getResponseType())
                && respuesta.getData() instanceof List<?> lista) {
            for (Object item : lista) {
                Paradero paradero = objectMapper.convertValue(item, Paradero.class);
                paraderos.put(paradero.getId(), paradero.getNombre());
            }
        } else {
            log.info("no se pudo obtener el catálogo de paraderos");
        }
        return paraderos;
    }

    private String nombreCliente(Integer clienteId, ObjectMapper objectMapper) {
        ResponseService respuesta = clienteClient.getCliente(clienteId);
        if (respuesta == null || !Constants.RESPONSE_TYPE_SUCCESS.equals(respuesta.getResponseType()) || respuesta.getData() == null) {
            log.info("el cliente {} no está disponible", clienteId);
            return NO_DISPONIBLE;
        }
        Cliente cliente = objectMapper.convertValue(respuesta.getData(), Cliente.class);
        return cliente.getNombre() + " " + cliente.getApaterno() + " " + cliente.getAmaterno();
    }

    private String nombreConductor(Integer conductorId, ObjectMapper objectMapper) {
        ResponseService respuesta = conductorClient.getConductor(conductorId);
        if (respuesta == null || !Constants.RESPONSE_TYPE_SUCCESS.equals(respuesta.getResponseType()) || respuesta.getData() == null) {
            log.info("el conductor {} no está disponible", conductorId);
            return NO_DISPONIBLE;
        }
        Conductor conductor = objectMapper.convertValue(respuesta.getData(), Conductor.class);
        return conductor.getNombre() + " " + conductor.getApaterno() + " " + conductor.getAmaterno();
    }

    private static String formatearFecha(Timestamp fecha) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(fecha.getTime()), ZoneId.systemDefault()).format(FORMATO_FECHA);
    }

    @Override
    @Transactional
    public void actualizaViaje(EventoViaje eventoViaje) {
        log.info("se actualiza el viaje {} con estatus {}", eventoViaje.viajeId(), eventoViaje.estatus());
        Optional<Viaje> viajeOpt = viajeRepository.findById(eventoViaje.viajeId());
        if (viajeOpt.isEmpty()) {
            log.info("no se puede actualizar porqué no existe el viaje");
        } else {
            Viaje viaje = viajeOpt.get();
            Timestamp ahora = Timestamp.valueOf(LocalDateTime.now(ZoneId.of("America/Mexico_City")));
            // Un viaje tiene un solo pago (@OneToOne): se actualiza el existente en lugar de insertar otro,
            // porque un segundo registro rompe getByViaje y la carga del viaje.
            Pago pago = pagoRepository.getByViaje(viaje)
                    .map(existente -> {
                        log.info("se actualiza el pago {} de {} a {}", existente.getId(), existente.getEstatus(), eventoViaje.estatus());
                        existente.setEstatus(eventoViaje.estatus());
                        existente.setModificado(ahora);
                        return existente;
                    })
                    .orElseGet(() -> {
                        log.info("el viaje no tenía pago registrado, se crea uno");
                        return Pago.builder()
                                .estatus(eventoViaje.estatus())
                                .creado(ahora)
                                .costo(eventoViaje.costo())
                                .viaje(viaje)
                                .build();
                    });
            log.info("se guarda el estatus");
            Pago pagoSaved = pagoRepository.save(pago);
            log.info("el viaje se ha actualizado con estatus {}", pagoSaved.getEstatus());
        }
    }
}
