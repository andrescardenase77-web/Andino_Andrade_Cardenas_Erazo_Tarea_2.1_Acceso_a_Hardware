package com.rutacampus.app.service;

import android.location.Location;

import androidx.annotation.NonNull;

import com.rutacampus.app.model.LugarCampus;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Utilidad para calcular la distancia aproximada al destino, generar los
 * puntos de la ruta a seguir en el mapa y validar el umbral de llegada.
 */
public final class CalculadorRuta {

    /**
     * Distancia minima en metros para considerar que el usuario alcanzo el destino (Regla #6).
     */
    public static final float DISTANCIA_MINIMA_LLEGADA_METROS = 15.0f;

    private static final int SEGMENTOS_INTERPOLADOS = 8;

    private CalculadorRuta() {
        // Clase de utilidad: no se instancia.
    }

    /**
     * Calcula la distancia aproximada en metros entre dos coordenadas geograficas.
     */
    public static float calcularDistanciaMetros(double latOrigen, double lonOrigen,
                                              double latDestino, double lonDestino) {
        float[] resultados = new float[1];
        Location.distanceBetween(latOrigen, lonOrigen, latDestino, lonDestino, resultados);
        return resultados[0];
    }

    /**
     * Sobrecarga para calcular distancia desde un {@link Location} hasta un {@link LugarCampus}.
     */
    public static float calcularDistanciaMetros(@NonNull Location origen,
                                              @NonNull LugarCampus destino) {
        return calcularDistanciaMetros(
                origen.getLatitude(),
                origen.getLongitude(),
                destino.getLatitud(),
                destino.getLongitud()
        );
    }

    /**
     * Regla de negocio #6: Valida si la distancia actual esta dentro del umbral de llegada.
     */
    public static boolean haLlegadoAlDestino(float distanciaMetros) {
        return distanciaMetros >= 0f && distanciaMetros <= DISTANCIA_MINIMA_LLEGADA_METROS;
    }

    /**
     * Regla de negocio #6: Valida directamente usando la ubicacion y el destino.
     */
    public static boolean haLlegadoAlDestino(@NonNull Location origen,
                                             @NonNull LugarCampus destino) {
        return haLlegadoAlDestino(calcularDistanciaMetros(origen, destino));
    }

    /**
     * Genera la secuencia de puntos {@link GeoPoint} entre la ubicacion actual y el destino
     * para dibujar la linea de ruta ({@code Polyline}) en osmdroid.
     */
    @NonNull
    public static List<GeoPoint> generarPuntosRuta(double latOrigen, double lonOrigen,
                                                   double latDestino, double lonDestino) {
        List<GeoPoint> puntos = new ArrayList<>(SEGMENTOS_INTERPOLADOS + 1);
        for (int i = 0; i <= SEGMENTOS_INTERPOLADOS; i++) {
            double fraccion = (double) i / SEGMENTOS_INTERPOLADOS;
            double lat = latOrigen + (latDestino - latOrigen) * fraccion;
            double lon = lonOrigen + (lonDestino - lonOrigen) * fraccion;
            puntos.add(new GeoPoint(lat, lon));
        }
        return puntos;
    }

    /**
     * Calcula la distancia total aproximada siguiendo los segmentos de una polilinea de ruta.
     */
    public static float calcularLongitudRutaMetros(@NonNull List<GeoPoint> puntos) {
        if (puntos.size() < 2) {
            return 0f;
        }
        float total = 0f;
        for (int i = 0; i < puntos.size() - 1; i++) {
            GeoPoint a = puntos.get(i);
            GeoPoint b = puntos.get(i + 1);
            total += calcularDistanciaMetros(
                    a.getLatitude(), a.getLongitude(),
                    b.getLatitude(), b.getLongitude());
        }
        return total;
    }

    /**
     * Sobrecarga para generar puntos de ruta desde {@link Location} hasta {@link LugarCampus}.
     */
    @NonNull
    public static List<GeoPoint> generarPuntosRuta(@NonNull Location origen,
                                                   @NonNull LugarCampus destino) {
        return generarPuntosRuta(
                origen.getLatitude(),
                origen.getLongitude(),
                destino.getLatitud(),
                destino.getLongitud()
        );
    }

    /**
     * Formatea la distancia en metros o kilometros para mostrarla en la interfaz.
     */
    @NonNull
    public static String formatearDistancia(float distanciaMetros) {
        if (distanciaMetros < 0f) {
            return "--";
        }
        if (distanciaMetros < 1000f) {
            return String.format(Locale.getDefault(), "%.0f m", distanciaMetros);
        }
        return String.format(Locale.getDefault(), "%.2f km", distanciaMetros / 1000f);
    }

    /**
     * Genera una indicacion textual de direccion cardinal hacia el destino.
     */
    @NonNull
    public static String generarIndicacionDireccion(double latOrigen, double lonOrigen,
                                                    double latDestino, double lonDestino) {
        float[] resultados = new float[2];
        Location.distanceBetween(latOrigen, lonOrigen, latDestino, lonDestino, resultados);
        float rumbo = (resultados[1] + 360f) % 360f;
        String distancia = formatearDistancia(resultados[0]);

        String direccion;
        if (rumbo >= 337.5f || rumbo < 22.5f) {
            direccion = "Norte";
        } else if (rumbo < 67.5f) {
            direccion = "Noreste";
        } else if (rumbo < 112.5f) {
            direccion = "Este";
        } else if (rumbo < 157.5f) {
            direccion = "Sureste";
        } else if (rumbo < 202.5f) {
            direccion = "Sur";
        } else if (rumbo < 247.5f) {
            direccion = "Suroeste";
        } else if (rumbo < 292.5f) {
            direccion = "Oeste";
        } else {
            direccion = "Noroeste";
        }

        return "Avanza hacia el " + direccion + " (" + distancia + ")";
    }
}
