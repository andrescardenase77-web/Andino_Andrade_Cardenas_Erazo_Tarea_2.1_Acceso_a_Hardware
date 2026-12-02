package com.rutacampus.app.viewmodel;

import android.app.Application;
import android.location.Location;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.rutacampus.app.R;
import com.rutacampus.app.model.EstadoRuta;
import com.rutacampus.app.model.EstadoRuta.Estado;
import com.rutacampus.app.model.LugarCampus;
import com.rutacampus.app.service.CalculadorRuta;
import com.rutacampus.app.service.GpsLocationHelper;
import com.rutacampus.app.service.RedVialCampus;

import org.osmdroid.util.GeoPoint;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ViewModel compartido entre InicioFragment, MapaFragment y LugaresFragment.
 *
 * Centraliza la lectura GPS en tiempo real, el calculo de distancia/ruta y
 * las 8 reglas de negocio del caso RutaCampus.
 */
public class RutaViewModel extends AndroidViewModel
        implements GpsLocationHelper.LocationListenerCallback {

    private static final float DISTANCIA_DESCONOCIDA = -1f;
    private static final float UMBRAL_RECALCULO_EXTERIOR_M = 25.0f;

    private final GpsLocationHelper gpsLocationHelper;
    private final ExecutorService routingExecutor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<EstadoRuta> estadoRutaLiveData = new MutableLiveData<>();
    private final MutableLiveData<LugarCampus> destinoSeleccionadoLiveData = new MutableLiveData<>();
    private final MutableLiveData<String> mensajeEventoLiveData = new MutableLiveData<>();

    private boolean tieneUbicacion = false;
    private double latitudActual = 0.0;
    private double longitudActual = 0.0;
    @Nullable
    private LugarCampus destinoSeleccionado = null;
    private boolean rutaActiva = false;
    private boolean destinoAlcanzado = false;

    @NonNull
    private volatile List<GeoPoint> ultimaRutaCalculada = Collections.emptyList();
    private double latUltimoOrigenRuta = Double.NaN;
    private double lonUltimoOrigenRuta = Double.NaN;
    private int idUltimoDestinoRuta = -1;
    private volatile boolean calculandoRuta = false;

    public RutaViewModel(@NonNull Application application) {
        super(application);
        this.gpsLocationHelper = new GpsLocationHelper(application);
        verificarEstadoUbicacion();
    }

    @NonNull
    public LiveData<EstadoRuta> getEstadoRuta() {
        return estadoRutaLiveData;
    }

    @NonNull
    public LiveData<LugarCampus> getDestinoSeleccionado() {
        return destinoSeleccionadoLiveData;
    }

    @NonNull
    public LiveData<String> getMensajeEvento() {
        return mensajeEventoLiveData;
    }

    public void limpiarMensajeEvento() {
        mensajeEventoLiveData.setValue(null);
    }

    /**
     * Regla de negocio #3 y #4: Selecciona el destino del campus.
     * Si ya existe una ruta activa hacia otro lugar, impide iniciar una segunda ruta.
     */
    public void seleccionarDestino(@Nullable LugarCampus destino) {
        if (rutaActiva && destino != null && !destino.equals(destinoSeleccionado)) {
            mensajeEventoLiveData.setValue(
                    getApplication().getString(R.string.ruta_ya_activa));
            return;
        }

        this.destinoSeleccionado = destino;
        this.destinoAlcanzado = false;
        this.ultimaRutaCalculada = Collections.emptyList();
        this.idUltimoDestinoRuta = -1;
        destinoSeleccionadoLiveData.setValue(destino);
        publicarEstadoActual(null);
        solicitarRecalculoRutaSiAplica();
    }

    /**
     * Inicia las actualizaciones GPS si existen permisos y el GPS esta encendido.
     */
    public void iniciarActualizacionesUbicacion() {
        boolean iniciadas = gpsLocationHelper.iniciarActualizaciones(this);
        if (iniciadas) {
            publicarEstadoActual(null);
        }
    }

    /**
     * Reevalua permisos y estado del GPS (por ejemplo al volver de Ajustes).
     */
    public void verificarEstadoUbicacion() {
        boolean permiso = gpsLocationHelper.tienePermisoUbicacion();
        boolean gps = gpsLocationHelper.estaGpsActivo();

        if (!permiso || !gps) {
            gpsLocationHelper.detenerActualizaciones();
            if (rutaActiva) {
                rutaActiva = false;
            }
            String aviso = !permiso
                    ? getApplication().getString(R.string.aviso_sin_permiso_ubicacion)
                    : getApplication().getString(R.string.aviso_gps_desactivado);
            publicarEstadoActual(aviso);
            return;
        }

        if (!gpsLocationHelper.isEscuchando()) {
            gpsLocationHelper.iniciarActualizaciones(this);
        }
        publicarEstadoActual(null);
    }

    /**
     * Reglas de negocio #1, #2, #3 y #4: Inicia la navegacion hacia el destino seleccionado.
     *
     * @return true si la ruta inicio correctamente; false si alguna regla lo impidio.
     */
    public boolean iniciarRuta() {
        if (!gpsLocationHelper.tienePermisoUbicacion()) {
            String msg = getApplication().getString(R.string.aviso_sin_permiso_ubicacion);
            mensajeEventoLiveData.setValue(msg);
            publicarEstadoActual(msg);
            return false;
        }

        if (!gpsLocationHelper.estaGpsActivo()) {
            String msg = getApplication().getString(R.string.aviso_gps_desactivado);
            mensajeEventoLiveData.setValue(msg);
            publicarEstadoActual(msg);
            return false;
        }

        if (destinoSeleccionado == null) {
            String msg = getApplication().getString(R.string.seleccionar_destino_primero);
            mensajeEventoLiveData.setValue(msg);
            publicarEstadoActual(msg);
            return false;
        }

        if (rutaActiva) {
            mensajeEventoLiveData.setValue(
                    getApplication().getString(R.string.ruta_ya_activa));
            return false;
        }

        rutaActiva = true;
        destinoAlcanzado = false;
        gpsLocationHelper.iniciarActualizaciones(this);

        if (tieneUbicacion) {
            solicitarRecalculoRutaSiAplica();
            evaluarProgresoEnRuta();
        } else {
            publicarEstadoActual("Buscando señal GPS...");
        }
        return true;
    }

    /**
     * Regla de negocio #7: Cancela la ruta activa.
     */
    public void cancelarRuta() {
        rutaActiva = false;
        destinoAlcanzado = false;
        destinoSeleccionado = null;
        ultimaRutaCalculada = Collections.emptyList();
        idUltimoDestinoRuta = -1;
        latUltimoOrigenRuta = Double.NaN;
        lonUltimoOrigenRuta = Double.NaN;
        destinoSeleccionadoLiveData.setValue(null);
        mensajeEventoLiveData.setValue("Ruta cancelada");
        publicarEstadoActual(null);
    }

    @Override
    public void onUbicacionActualizada(@NonNull Location location) {
        this.tieneUbicacion = true;
        this.latitudActual = location.getLatitude();
        this.longitudActual = location.getLongitude();

        solicitarRecalculoRutaSiAplica();
        if (rutaActiva && destinoSeleccionado != null) {
            evaluarProgresoEnRuta();
        } else {
            publicarEstadoActual(null);
        }
    }

    @Override
    public void onSinAccesoUbicacion(boolean permisoConcedido, boolean gpsActivo) {
        rutaActiva = false;
        String aviso = !permisoConcedido
                ? getApplication().getString(R.string.aviso_sin_permiso_ubicacion)
                : getApplication().getString(R.string.aviso_gps_desactivado);
        publicarEstadoActual(aviso);
    }

    private void evaluarProgresoEnRuta() {
        if (destinoSeleccionado == null || !tieneUbicacion) {
            publicarEstadoActual(null);
            return;
        }

        float distancia = CalculadorRuta.calcularDistanciaMetros(
                latitudActual,
                longitudActual,
                destinoSeleccionado.getLatitud(),
                destinoSeleccionado.getLongitud()
        );

        if (CalculadorRuta.haLlegadoAlDestino(distancia)) {
            rutaActiva = false;
            destinoAlcanzado = true;
            String msgLlegada = getApplication().getString(R.string.destino_alcanzado);
            mensajeEventoLiveData.setValue(msgLlegada);
            publicarEstadoActual(msgLlegada);
        } else {
            publicarEstadoActual(null);
        }
    }

    private void publicarEstadoActual(@Nullable String mensajePersonalizado) {
        boolean permiso = gpsLocationHelper.tienePermisoUbicacion();
        boolean gps = gpsLocationHelper.estaGpsActivo();

        Estado estado;
        if (!permiso || !gps) {
            estado = Estado.SIN_ACCESO;
        } else if (destinoAlcanzado && destinoSeleccionado != null) {
            estado = Estado.DESTINO_ALCANZADO;
        } else if (rutaActiva && destinoSeleccionado != null) {
            estado = Estado.EN_RUTA;
        } else if (destinoSeleccionado != null) {
            estado = Estado.LISTO;
        } else {
            estado = Estado.SIN_DESTINO;
        }

        float distancia = DISTANCIA_DESCONOCIDA;
        List<GeoPoint> puntosRuta = Collections.emptyList();
        String indicacion = null;

        if (tieneUbicacion && destinoSeleccionado != null) {
            indicacion = CalculadorRuta.generarIndicacionDireccion(
                    latitudActual,
                    longitudActual,
                    destinoSeleccionado.getLatitud(),
                    destinoSeleccionado.getLongitud()
            );
            boolean cacheValida = idUltimoDestinoRuta == destinoSeleccionado.getId()
                    && !ultimaRutaCalculada.isEmpty();
            if (cacheValida) {
                distancia = CalculadorRuta.calcularLongitudRutaMetros(ultimaRutaCalculada);
                if (estado == Estado.EN_RUTA) {
                    puntosRuta = ultimaRutaCalculada;
                }
            } else {
                distancia = CalculadorRuta.calcularDistanciaMetros(
                        latitudActual,
                        longitudActual,
                        destinoSeleccionado.getLatitud(),
                        destinoSeleccionado.getLongitud()
                );
                if (estado == Estado.EN_RUTA) {
                    puntosRuta = CalculadorRuta.generarPuntosRuta(
                            latitudActual,
                            longitudActual,
                            destinoSeleccionado.getLatitud(),
                            destinoSeleccionado.getLongitud()
                    );
                }
            }
        }

        EstadoRuta nuevoEstado = new EstadoRuta(
                estado,
                permiso,
                gps,
                tieneUbicacion,
                latitudActual,
                longitudActual,
                destinoSeleccionado,
                distancia,
                puntosRuta,
                indicacion,
                mensajePersonalizado
        );
        estadoRutaLiveData.postValue(nuevoEstado);
    }

    private void solicitarRecalculoRutaSiAplica() {
        if (!tieneUbicacion || destinoSeleccionado == null || calculandoRuta) {
            return;
        }
        LugarCampus destino = destinoSeleccionado;
        double lat = latitudActual;
        double lon = longitudActual;

        boolean mismoDestino = idUltimoDestinoRuta == destino.getId()
                && !ultimaRutaCalculada.isEmpty();
        if (mismoDestino && !Double.isNaN(latUltimoOrigenRuta)) {
            float mov = CalculadorRuta.calcularDistanciaMetros(
                    lat, lon, latUltimoOrigenRuta, lonUltimoOrigenRuta);
            boolean cercaCampus = RedVialCampus.estaCercaDelCampus(getApplication(), lat, lon);
            float umbral = cercaCampus ? 4.0f : UMBRAL_RECALCULO_EXTERIOR_M;
            if (mov < umbral) {
                return;
            }
        }

        calculandoRuta = true;
        routingExecutor.execute(() -> {
            try {
                List<GeoPoint> ruta = RedVialCampus.calcularRutaPorCalles(
                        getApplication(), lat, lon, destino);
                ultimaRutaCalculada = ruta;
                latUltimoOrigenRuta = lat;
                lonUltimoOrigenRuta = lon;
                idUltimoDestinoRuta = destino.getId();
                publicarEstadoActual(null);
            } finally {
                calculandoRuta = false;
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        gpsLocationHelper.detenerActualizaciones();
        routingExecutor.shutdownNow();
    }
}
