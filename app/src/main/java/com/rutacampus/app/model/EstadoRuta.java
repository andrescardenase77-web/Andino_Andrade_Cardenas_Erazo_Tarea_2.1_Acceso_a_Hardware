package com.rutacampus.app.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.osmdroid.util.GeoPoint;

import java.util.Collections;
import java.util.List;

/**
 * Representa el estado actual de la navegacion GPS dentro del campus.
 *
 * Centraliza los datos que comparten InicioFragment, MapaFragment y
 * LugaresFragment a traves de {@link com.rutacampus.app.viewmodel.RutaViewModel}.
 */
public class EstadoRuta {

    /**
     * Estados posibles del flujo de navegacion (Reglas de negocio #1 a #8).
     */
    public enum Estado {
        SIN_DESTINO,
        LISTO,
        EN_RUTA,
        DESTINO_ALCANZADO,
        SIN_ACCESO
    }

    private final Estado estado;
    private final boolean permisoConcedido;
    private final boolean gpsActivo;
    private final boolean tieneUbicacion;
    private final double latitudActual;
    private final double longitudActual;
    @Nullable
    private final LugarCampus destinoSeleccionado;
    private final float distanciaMetros;
    @NonNull
    private final List<GeoPoint> puntosRuta;
    @Nullable
    private final String indicacionRuta;
    @Nullable
    private final String mensajeEstado;

    public EstadoRuta(@NonNull Estado estado,
                      boolean permisoConcedido,
                      boolean gpsActivo,
                      boolean tieneUbicacion,
                      double latitudActual,
                      double longitudActual,
                      @Nullable LugarCampus destinoSeleccionado,
                      float distanciaMetros,
                      @Nullable List<GeoPoint> puntosRuta,
                      @Nullable String indicacionRuta,
                      @Nullable String mensajeEstado) {
        this.estado = estado;
        this.permisoConcedido = permisoConcedido;
        this.gpsActivo = gpsActivo;
        this.tieneUbicacion = tieneUbicacion;
        this.latitudActual = latitudActual;
        this.longitudActual = longitudActual;
        this.destinoSeleccionado = destinoSeleccionado;
        this.distanciaMetros = distanciaMetros;
        this.puntosRuta = puntosRuta == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(puntosRuta);
        this.indicacionRuta = indicacionRuta;
        this.mensajeEstado = mensajeEstado;
    }

    @NonNull
    public Estado getEstado() {
        return estado;
    }

    public boolean isPermisoConcedido() {
        return permisoConcedido;
    }

    public boolean isGpsActivo() {
        return gpsActivo;
    }

    public boolean tieneAccesoUbicacion() {
        return permisoConcedido && gpsActivo;
    }

    public boolean isTieneUbicacion() {
        return tieneUbicacion;
    }

    public double getLatitudActual() {
        return latitudActual;
    }

    public double getLongitudActual() {
        return longitudActual;
    }

    @Nullable
    public LugarCampus getDestinoSeleccionado() {
        return destinoSeleccionado;
    }

    public float getDistanciaMetros() {
        return distanciaMetros;
    }

    @NonNull
    public List<GeoPoint> getPuntosRuta() {
        return puntosRuta;
    }

    @Nullable
    public String getIndicacionRuta() {
        return indicacionRuta;
    }

    @Nullable
    public String getMensajeEstado() {
        return mensajeEstado;
    }

    public boolean isRutaActiva() {
        return estado == Estado.EN_RUTA;
    }

    public boolean isDestinoAlcanzado() {
        return estado == Estado.DESTINO_ALCANZADO;
    }
}
