package com.transporte.viajes.repositories;

import com.transporte.viajes.entities.Viaje;
import com.transporte.viajes.enums.PagoStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ViajeRepository extends JpaRepository<Viaje, Integer> {
    /** Todos los viajes con su pago en una sola consulta. */
    @Query("select v from Viaje v left join fetch v.pago order by v.id")
    List<Viaje> findAllConPago();

    /** Viajes cuyo pago tiene el estatus dado, con el pago en la misma consulta. */
    @Query("select v from Viaje v join fetch v.pago p where p.estatus = :estatus order by v.id")
    List<Viaje> findAllConPagoPorEstatus(@Param("estatus") PagoStatus estatus);
}
