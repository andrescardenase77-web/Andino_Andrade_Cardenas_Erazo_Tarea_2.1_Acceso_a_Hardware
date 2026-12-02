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
                "Garita principal sobre la Av. General Rumiñahui.",
                -0.31498,
                -78.44235));

        lugares.add(new LugarCampus(
                2,
                "Biblioteca",
                "Biblioteca Alejandro Segovia, salas de lectura y estudio.",
                -0.31404,
                -78.44379));

        lugares.add(new LugarCampus(
                3,
                "Laboratorio",
                "Laboratorios de Ingeniería y Cómputo del campus.",
                -0.31484,
                -78.44637));

        lugares.add(new LugarCampus(
                4,
                "Bloque académico",
                "Bloque Central de aulas (Bloques A, B, C y D).",
                -0.31401,
                -78.44548));

        lugares.add(new LugarCampus(
                5,
                "Cafetería",
                "Restaurante y cafetería estudiantil junto al área central.",
                -0.31502,
                -78.44573));

        lugares.add(new LugarCampus(
                6,
                "Parada de buses",
                "Parada de buses ESPE en la Av. General Rumiñahui.",
                -0.31542,
                -78.44213));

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
