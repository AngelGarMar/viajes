package com.transporte.viajes.constants;

public class Constants {
    public static final String RESPONSE_TYPE_SUCCESS = "0";
    public static final String RESPONSE_TYPE_ERROR = "1";
    public static final String RESPONSE_TYPE_WARNING = "2";
    public static final String MISSED_INFORMATION = "Faltan datos.";
    public static final String CLIENT_UNKNOWN = "El cliente no existe.";
    public static final String PARADEROS_UNKNOWN = "Los paraderos no existen, no se puede crear el viaje.";
    public static final String DRIVER_UNKNOWN = "No existe el conductor, no se puede crear el viaje.";
    public static final String VEHICLE_INACTIVE = "El conductor no tiene un vehículo activo, no se puede crear el viaje.";
    public static final String USER_UNKNOWN = "No existe el usuario, no se puede crear el viaje.";
    public static final String PLACES_INVALID = "Los lugares deben ser mayores a 0.";
    public static final String PLACE_TYPE_UNKNOWN = "No existe el tipo de lugar, no se puede crear el viaje.";
    public static final String VIAJE_CREATED = "Viaje creado exitosamente.";
    public static final String CREATE_VIAJE_DISABLED = "La creación de viajes está deshabilitada por configuración.";
    public static final String GET_TRAVELS = "Viajes obtenidos correctamente.";

    public static final int ESTATUS_ACTIVO = 1;
    // Ids del catálogo `tipos` (mismos que los INSERT de BD/viajes/script.sql)
    public static final int TIPO_BOLETO_ADULTO = 1;
    public static final int TIPO_BOLETO_MENOR = 2;
    public static final int TIPO_BOLETO_PAQUETERIA = 3;
    public static final int TIPO_BOLETO_ADULTO_MAYOR = 4;
    public static final int TIPO_BOLETO_CORTESIA = 5;

}
