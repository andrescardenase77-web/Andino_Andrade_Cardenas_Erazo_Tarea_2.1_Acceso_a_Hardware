package com.rutacampus.app.model;

/**
 * POJO que representa un destino dentro del campus universitario.
 *
 * Es el modelo compartido entre la pestana Lugares (David) y los modulos que
 * consumen el destino seleccionado (RutaViewModel de Isaac, Inicio/Mapa de Uriel).
 */
public class LugarCampus {

    private final int id;
    private final String nombre;
    private final String descripcion;
    private final double latitud;
    private final double longitud;

    public LugarCampus(int id, String nombre, String descripcion,
                       double latitud, double longitud) {
        this.id = id;
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.latitud = latitud;
        this.longitud = longitud;
    }

    public int getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public double getLatitud() {
        return latitud;
    }

    public double getLongitud() {
        return longitud;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof LugarCampus)) {
            return false;
        }
        LugarCampus otro = (LugarCampus) obj;
        return id == otro.id;
    }

    @Override
    public int hashCode() {
        return id;
    }
}
