package com.rutacampus.app.service;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

/**
 * Helper encargado de verificar permisos/GPS activo y gestionar las
 * actualizaciones continuas de ubicacion mediante FusedLocationProviderClient.
 *
 * Implementa la base de las reglas de negocio #2 (GPS activo), #5 (actualizacion
 * durante el desplazamiento) y #8 (informar cuando no hay acceso a ubicacion).
 */
public class GpsLocationHelper {

    public interface LocationListenerCallback {
        void onUbicacionActualizada(@NonNull Location location);

        void onSinAccesoUbicacion(boolean permisoConcedido, boolean gpsActivo);
    }

    private static final long INTERVALO_ACTUALIZACION_MS = 3000L;
    private static final long INTERVALO_MINIMO_MS = 1500L;
    private static final float DISTANCIA_MINIMA_ACTUALIZACION_M = 2.0f;

    private final Context appContext;
    private final FusedLocationProviderClient fusedLocationClient;
    @Nullable
    private final LocationManager locationManager;
    @Nullable
    private LocationCallback locationCallback;
    private boolean escuchando = false;

    public GpsLocationHelper(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.fusedLocationClient = LocationServices.getFusedLocationProviderClient(appContext);
        this.locationManager = (LocationManager) appContext.getSystemService(Context.LOCATION_SERVICE);
    }

    /**
     * Verifica si la aplicacion tiene permiso de ubicacion precisa o aproximada.
     */
    public boolean tienePermisoUbicacion() {
        boolean fineGranted = ContextCompat.checkSelfPermission(
                appContext, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;

        boolean coarseGranted = ContextCompat.checkSelfPermission(
                appContext, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;

        return fineGranted || coarseGranted;
    }

    /**
     * Regla de negocio #2: Verifica si el proveedor GPS del dispositivo esta encendido.
     */
    public boolean estaGpsActivo() {
        return locationManager != null
                && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
    }

    /**
     * Indica si se cumplen ambas condiciones: permiso concedido y GPS encendido.
     */
    public boolean tieneAccesoUbicacion() {
        return tienePermisoUbicacion() && estaGpsActivo();
    }

    /**
     * Solicita la ultima ubicacion conocida sin iniciar escucha continua.
     */
    @SuppressLint("MissingPermission")
    public void obtenerUltimaUbicacion(@NonNull LocationListenerCallback callback) {
        boolean permiso = tienePermisoUbicacion();
        boolean gps = estaGpsActivo();
        if (!permiso || !gps) {
            callback.onSinAccesoUbicacion(permiso, gps);
            return;
        }

        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        callback.onUbicacionActualizada(location);
                    }
                });
    }

    /**
     * Regla de negocio #5: Inicia actualizaciones continuas durante el desplazamiento.
     *
     * @return true si las actualizaciones comenzaron; false si falta permiso o GPS.
     */
    @SuppressLint("MissingPermission")
    public boolean iniciarActualizaciones(@NonNull LocationListenerCallback callback) {
        boolean permiso = tienePermisoUbicacion();
        boolean gps = estaGpsActivo();
        if (!permiso || !gps) {
            detenerActualizaciones();
            callback.onSinAccesoUbicacion(permiso, gps);
            return false;
        }

        if (escuchando) {
            return true;
        }

        LocationRequest locationRequest = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                INTERVALO_ACTUALIZACION_MS
        )
                .setMinUpdateIntervalMillis(INTERVALO_MINIMO_MS)
                .setMinUpdateDistanceMeters(DISTANCIA_MINIMA_ACTUALIZACION_M)
                .build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                Location ultima = locationResult.getLastLocation();
                if (ultima != null) {
                    callback.onUbicacionActualizada(ultima);
                }
            }
        };

        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        callback.onUbicacionActualizada(location);
                    }
                });

        fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
        );
        escuchando = true;
        return true;
    }

    /**
     * Detiene las actualizaciones continuas para ahorrar bateria y liberar recursos.
     */
    public void detenerActualizaciones() {
        if (escuchando && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
        locationCallback = null;
        escuchando = false;
    }

    public boolean isEscuchando() {
        return escuchando;
    }
}
