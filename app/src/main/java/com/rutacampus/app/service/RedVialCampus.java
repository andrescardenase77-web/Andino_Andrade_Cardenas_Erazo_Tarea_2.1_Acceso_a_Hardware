package com.rutacampus.app.service;

import android.content.Context;
import android.location.Location;

import androidx.annotation.NonNull;

import com.rutacampus.app.model.LugarCampus;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;

/**
 * Grafo vial y peatonal del Campus Matriz ESPE (Sangolqui) extraido de OpenStreetMap.
 *
 * Calcula rutas siguiendo las calles y senderos reales mediante el algoritmo de Dijkstra
 * dentro del campus, y consulta OSRM cuando el usuario inicia desde fuera del campus
 * hasta la Entrada principal de la ESPE.
 */
public final class RedVialCampus {

    private static final String ASSET_RED_VIAL = "espe_red_vial.json";
    private static final double ENTRADA_ESPE_LAT = -0.31498;
    private static final double ENTRADA_ESPE_LON = -78.44235;
    private static final float RADIO_CAMPUS_METROS = 300.0f;
    private static final int OSRM_TIMEOUT_MS = 5000;

    private static double[] latitudes;
    private static double[] longitudes;
    private static List<List<Arista>> grafo;
    private static boolean cargado = false;

    private static final class Arista {
        final int destino;
        final float pesoMetros;

        Arista(int destino, float pesoMetros) {
            this.destino = destino;
            this.pesoMetros = pesoMetros;
        }
    }

    private static final class NodoDist {
        final int id;
        final float dist;

        NodoDist(int id, float dist) {
            this.id = id;
            this.dist = dist;
        }
    }

    private RedVialCampus() {
    }

    private static synchronized void asegurarCargado(@NonNull Context context) {
        if (cargado) {
            return;
        }
        try (InputStream is = context.getApplicationContext().getAssets().open(ASSET_RED_VIAL);
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }

            JSONObject json = new JSONObject(sb.toString());
            JSONArray nodosJson = json.getJSONArray("n");
            JSONArray aristasJson = json.getJSONArray("e");

            int n = nodosJson.length();
            latitudes = new double[n];
            longitudes = new double[n];
            grafo = new ArrayList<>(n);

            for (int i = 0; i < n; i++) {
                JSONArray coord = nodosJson.getJSONArray(i);
                latitudes[i] = coord.getDouble(0);
                longitudes[i] = coord.getDouble(1);
                grafo.add(new ArrayList<>());
            }

            float[] res = new float[1];
            for (int i = 0; i < aristasJson.length(); i++) {
                JSONArray edge = aristasJson.getJSONArray(i);
                int u = edge.getInt(0);
                int v = edge.getInt(1);
                Location.distanceBetween(latitudes[u], longitudes[u], latitudes[v], longitudes[v], res);
                float peso = Math.max(0.5f, res[0]);
                grafo.get(u).add(new Arista(v, peso));
                grafo.get(v).add(new Arista(u, peso));
            }
            cargado = true;
        } catch (Exception ignored) {
            latitudes = new double[0];
            longitudes = new double[0];
            grafo = Collections.emptyList();
            cargado = true;
        }
    }

    /**
     * Indica si la coordenada actual se encuentra dentro o junto al campus ESPE.
     */
    public static boolean estaCercaDelCampus(@NonNull Context context, double lat, double lon) {
        asegurarCargado(context);
        if (latitudes.length == 0) {
            return false;
        }
        int cercano = encontrarNodoMasCercano(lat, lon);
        if (cercano < 0) {
            return false;
        }
        float[] res = new float[1];
        Location.distanceBetween(lat, lon, latitudes[cercano], longitudes[cercano], res);
        return res[0] <= RADIO_CAMPUS_METROS;
    }

    /**
     * Calcula una ruta realista por calles y senderos desde la ubicacion actual hasta el destino.
     * Debe invocarse desde un hilo secundario si el usuario puede encontrarse fuera del campus.
     */
    @NonNull
    public static List<GeoPoint> calcularRutaPorCalles(@NonNull Context context,
                                                       double latOrigen,
                                                       double lonOrigen,
                                                       @NonNull LugarCampus destino) {
        asegurarCargado(context);
        if (latitudes.length == 0) {
            return CalculadorRuta.generarPuntosRuta(
                    latOrigen, lonOrigen, destino.getLatitud(), destino.getLongitud());
        }

        int nodoOrigen = encontrarNodoMasCercano(latOrigen, lonOrigen);
        int nodoDestino = encontrarNodoMasCercano(destino.getLatitud(), destino.getLongitud());
        if (nodoOrigen < 0 || nodoDestino < 0) {
            return CalculadorRuta.generarPuntosRuta(
                    latOrigen, lonOrigen, destino.getLatitud(), destino.getLongitud());
        }

        float distAlCampus = distancia(latOrigen, lonOrigen, latitudes[nodoOrigen], longitudes[nodoOrigen]);
        List<GeoPoint> rutaFinal = new ArrayList<>();
        rutaFinal.add(new GeoPoint(latOrigen, lonOrigen));

        if (distAlCampus <= RADIO_CAMPUS_METROS) {
            List<GeoPoint> tramoInterno = ejecutarDijkstra(nodoOrigen, nodoDestino);
            rutaFinal.addAll(tramoInterno);
        } else {
            // Origen fuera del campus: ruta por calles de la ciudad via OSRM hasta el acceso ESPE
            boolean esAccesoExterior = destino.getId() == 1 || destino.getId() == 6;
            double objetivoExternoLat = esAccesoExterior ? destino.getLatitud() : ENTRADA_ESPE_LAT;
            double objetivoExternoLon = esAccesoExterior ? destino.getLongitud() : ENTRADA_ESPE_LON;

            List<GeoPoint> tramoExterno = consultarOsrmPorCalles(
                    latOrigen, lonOrigen, objetivoExternoLat, objetivoExternoLon);

            if (!tramoExterno.isEmpty()) {
                rutaFinal.addAll(tramoExterno);
                if (!esAccesoExterior) {
                    int nodoEntrada = encontrarNodoMasCercano(ENTRADA_ESPE_LAT, ENTRADA_ESPE_LON);
                    if (nodoEntrada >= 0) {
                        rutaFinal.addAll(ejecutarDijkstra(nodoEntrada, nodoDestino));
                    }
                }
            } else {
                // Respaldo offline usando el grafo del campus
                rutaFinal.addAll(ejecutarDijkstra(nodoOrigen, nodoDestino));
            }
        }

        rutaFinal.add(new GeoPoint(destino.getLatitud(), destino.getLongitud()));
        return rutaFinal;
    }

    private static int encontrarNodoMasCercano(double lat, double lon) {
        int mejorIdx = -1;
        float mejorDist = Float.MAX_VALUE;
        float[] res = new float[1];
        for (int i = 0; i < latitudes.length; i++) {
            Location.distanceBetween(lat, lon, latitudes[i], longitudes[i], res);
            if (res[0] < mejorDist) {
                mejorDist = res[0];
                mejorIdx = i;
            }
        }
        return mejorIdx;
    }

    @NonNull
    private static List<GeoPoint> ejecutarDijkstra(int origen, int destino) {
        int n = latitudes.length;
        float[] dist = new float[n];
        int[] prev = new int[n];
        Arrays.fill(dist, Float.MAX_VALUE);
        Arrays.fill(prev, -1);

        dist[origen] = 0f;
        PriorityQueue<NodoDist> pq = new PriorityQueue<>(
                Comparator.comparingDouble(a -> a.dist));
        pq.add(new NodoDist(origen, 0f));

        while (!pq.isEmpty()) {
            NodoDist actual = pq.poll();
            if (actual == null) {
                break;
            }
            if (actual.id == destino) {
                break;
            }
            if (actual.dist > dist[actual.id]) {
                continue;
            }
            for (Arista arista : grafo.get(actual.id)) {
                float nuevaDist = actual.dist + arista.pesoMetros;
                if (nuevaDist < dist[arista.destino]) {
                    dist[arista.destino] = nuevaDist;
                    prev[arista.destino] = actual.id;
                    pq.add(new NodoDist(arista.destino, nuevaDist));
                }
            }
        }

        if (prev[destino] == -1 && origen != destino) {
            return Collections.emptyList();
        }

        List<GeoPoint> camino = new ArrayList<>();
        int cursor = destino;
        while (cursor != -1) {
            camino.add(new GeoPoint(latitudes[cursor], longitudes[cursor]));
            if (cursor == origen) {
                break;
            }
            cursor = prev[cursor];
        }
        Collections.reverse(camino);
        return camino;
    }

    @NonNull
    private static List<GeoPoint> consultarOsrmPorCalles(double latOrigen,
                                                         double lonOrigen,
                                                         double latDestino,
                                                         double lonDestino) {
        HttpURLConnection conn = null;
        try {
            String urlStr = String.format(
                    Locale.US,
                    "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
                    lonOrigen, latOrigen, lonDestino, latDestino
            );
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(OSRM_TIMEOUT_MS);
            conn.setReadTimeout(OSRM_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "RutaCampusESPE/1.0");

            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return Collections.emptyList();
            }

            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }

            JSONObject json = new JSONObject(sb.toString());
            JSONArray routes = json.optJSONArray("routes");
            if (routes == null || routes.length() == 0) {
                return Collections.emptyList();
            }
            JSONArray coords = routes.getJSONObject(0)
                    .getJSONObject("geometry")
                    .getJSONArray("coordinates");

            List<GeoPoint> puntos = new ArrayList<>(coords.length());
            for (int i = 0; i < coords.length(); i++) {
                JSONArray pt = coords.getJSONArray(i);
                double lon = pt.getDouble(0);
                double lat = pt.getDouble(1);
                puntos.add(new GeoPoint(lat, lon));
            }
            return puntos;
        } catch (Exception ignored) {
            return Collections.emptyList();
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static float distancia(double lat1, double lon1, double lat2, double lon2) {
        float[] res = new float[1];
        Location.distanceBetween(lat1, lon1, lat2, lon2, res);
        return res[0];
    }
}
