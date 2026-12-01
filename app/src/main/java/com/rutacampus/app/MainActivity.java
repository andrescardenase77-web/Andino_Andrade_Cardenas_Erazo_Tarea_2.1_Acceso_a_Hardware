package com.rutacampus.app;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;

// TODO: Descomentar cuando los compañeros suban sus módulos correspondientes:
// import androidx.lifecycle.ViewModelProvider;
// import com.rutacampus.app.ui.inicio.InicioFragment;   // [Uriel]
// import com.rutacampus.app.ui.mapa.MapaFragment;       // [Uriel]
// import com.rutacampus.app.ui.lugares.LugaresFragment; // [David]
// import com.rutacampus.app.viewmodel.RutaViewModel;    // [Isaac]

public class MainActivity extends AppCompatActivity {

    private LinearLayout layoutBannerSinUbicacion;
    private TextView tvBannerSinUbicacion;
    private MaterialButton btnBannerAccion;
    private BottomNavigationView bottomNavigationView;

    // TODO: Descomentar cuando Isaac implemente RutaViewModel
    // private RutaViewModel rutaViewModel;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        actualizarEstadoAccesoUbicacion();
                        // TODO: Notificar a RutaViewModel cuando Isaac lo implemente
                        // if (tienePermisoUbicacion() && estaGpsActivo()) {
                        //     rutaViewModel.iniciarActualizacionesUbicacion();
                        // }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        layoutBannerSinUbicacion = findViewById(R.id.layout_banner_sin_ubicacion);
        tvBannerSinUbicacion = findViewById(R.id.tv_banner_sin_ubicacion);
        btnBannerAccion = findViewById(R.id.btn_banner_accion);
        bottomNavigationView = findViewById(R.id.bottom_navigation);

        // TODO: Inicializar ViewModel compartido cuando Isaac suba RutaViewModel
        // rutaViewModel = new ViewModelProvider(this).get(RutaViewModel.class);

        configurarNavegacionInferior();

        if (savedInstanceState == null) {
            bottomNavigationView.setSelectedItemId(R.id.nav_inicio);
        }

        // Regla de negocio #1: Solicitar permiso de ubicación al iniciar si no está concedido
        if (!tienePermisoUbicacion()) {
            solicitarPermisosUbicacion();
        } else {
            actualizarEstadoAccesoUbicacion();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reevaluar permisos y estado del GPS al volver de Ajustes del sistema
        actualizarEstadoAccesoUbicacion();
    }

    private void configurarNavegacionInferior() {
        bottomNavigationView.setOnItemSelectedListener(item -> {
            Fragment fragmentSeleccionado = null;
            int itemId = item.getItemId();

            if (itemId == R.id.nav_inicio) {
                // TODO: Descomentar cuando Uriel implemente InicioFragment
                // fragmentSeleccionado = new InicioFragment();
            } else if (itemId == R.id.nav_mapa) {
                // TODO: Descomentar cuando Uriel implemente MapaFragment
                // fragmentSeleccionado = new MapaFragment();
            } else if (itemId == R.id.nav_lugares) {
                // TODO: Descomentar cuando David implemente LugaresFragment
                // fragmentSeleccionado = new LugaresFragment();
            }

            if (fragmentSeleccionado != null) {
                cargarFragmento(fragmentSeleccionado);
            }
            return true;
        });
    }

    private void cargarFragmento(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }

    /**
     * Regla de negocio #1: Solicita ACCESS_FINE_LOCATION y ACCESS_COARSE_LOCATION en tiempo de ejecución.
     */
    private void solicitarPermisosUbicacion() {
        locationPermissionLauncher.launch(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        });
    }

    /**
     * Verifica si la aplicación cuenta con permiso de ubicación precisa o aproximada.
     */
    private boolean tienePermisoUbicacion() {
        boolean fineGranted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;

        boolean coarseGranted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;

        return fineGranted || coarseGranted;
    }

    /**
     * Verifica si el proveedor GPS del dispositivo está encendido.
     */
    private boolean estaGpsActivo() {
        LocationManager locationManager =
                (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        return locationManager != null
                && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
    }

    /**
     * Regla de negocio #8: Informa mediante un banner si no existe acceso a ubicación
     * (por permiso denegado o por GPS desactivado).
     */
    private void actualizarEstadoAccesoUbicacion() {
        if (!tienePermisoUbicacion()) {
            layoutBannerSinUbicacion.setBackgroundColor(
                    ContextCompat.getColor(this, R.color.color_banner_error_bg));
            tvBannerSinUbicacion.setText(R.string.aviso_sin_permiso_ubicacion);
            btnBannerAccion.setText(R.string.accion_conceder_permiso);
            btnBannerAccion.setOnClickListener(v -> solicitarPermisosUbicacion());
            layoutBannerSinUbicacion.setVisibility(View.VISIBLE);
        } else if (!estaGpsActivo()) {
            layoutBannerSinUbicacion.setBackgroundColor(
                    ContextCompat.getColor(this, R.color.color_banner_warning_bg));
            tvBannerSinUbicacion.setText(R.string.aviso_gps_desactivado);
            btnBannerAccion.setText(R.string.accion_activar_gps);
            btnBannerAccion.setOnClickListener(v -> abrirAjustesUbicacion());
            layoutBannerSinUbicacion.setVisibility(View.VISIBLE);
        } else {
            layoutBannerSinUbicacion.setVisibility(View.GONE);
        }
    }

    private void abrirAjustesUbicacion() {
        Intent intent = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
        startActivity(intent);
    }
}
