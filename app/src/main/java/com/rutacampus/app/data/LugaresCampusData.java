package com.rutacampus.app.data;

import com.rutacampus.app.model.LugarCampus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Catalogo fijo de los 6 lugares del campus con sus coordenadas GPS.
 *
 * Al ser un catalogo estatico, la lista se crea una sola vez y se expone como
 * solo lectura para que los adaptadores no la modifiquen por accidente.
 */
public final class LugaresCampusData {

    private static final List<LugarCampus> LUGARES;

    static {
        List<LugarCampus> lugares = new ArrayList<>();

        lugares.add(new LugarCampus(
                1,
                "Entrada principal",
                "Acceso peatonal y vehicular principal al campus.",
                -0.20990,
                -78.48960));

        lugares.add(new LugarCampus(
                2,
                "Biblioteca",
                "Sala de lectura, prestamo de libros y zonas de estudio.",
                -0.21050,
                -78.48910));

        lugares.add(new LugarCampus(
                3,
                "Laboratorio",
                "Laboratorios de computo y practicas especializadas.",
                -0.21110,
                -78.48840));

        lugares.add(new LugarCampus(
                4,
                "Bloque academico",
                "Aulas y oficinas de las carreras del campus.",
                -0.21020,
                -78.48800));

        lugares.add(new LugarCampus(
                5,
                "Cafeteria",
                "Area de alimentos y descanso de la comunidad universitaria.",
                -0.21080,
                -78.48990));

        lugares.add(new LugarCampus(
                6,
                "Parada de buses",
                "Punto de embarque del transporte publico cercano al campus.",
                -0.20940,
                -78.48870));

        LUGARES = Collections.unmodifiableList(lugares);
    }

    private LugaresCampusData() {
        // Clase de utilidad: no se instancia.
    }

    /**
     * Devuelve el catalogo completo de lugares del campus (solo lectura).
     */
    public static List<LugarCampus> getLugares() {
        return LUGARES;
    }

    /**
     * Busca un lugar por su identificador. Devuelve null si no existe.
     */
    public static LugarCampus getLugarPorId(int id) {
        for (LugarCampus lugar : LUGARES) {
            if (lugar.getId() == id) {
                return lugar;
            }
        }
        return null;
    }
}
