package com.rutacampus.app.ui.mapa;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.rutacampus.app.MainActivity;
import com.rutacampus.app.R;
import com.rutacampus.app.model.EstadoRuta;
import com.rutacampus.app.model.EstadoRuta.Estado;
import com.rutacampus.app.model.LugarCampus;
import com.rutacampus.app.service.CalculadorRuta;
import com.rutacampus.app.viewmodel.RutaViewModel;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.io.File;
import java.util.Arrays;
import java.util.List;

/**
 * Pestana "Mapa": muestra la ubicacion en vivo del usuario, el marcador del
 * destino seleccionado, la polilinea de la ruta a seguir, control de cancelar
 * ruta y el aviso "Destino alcanzado".
 */
public class MapaFragment extends Fragment {

    private static final double CAMPUS_CENTRO_LAT = -0.31455;
    private static final double CAMPUS_CENTRO_LON = -78.44435;
    private static final double ZOOM_CAMPUS = 17.2;
    private static final float ANCHO_LINEA_RUTA = 10.0f;

    private RutaViewModel rutaViewModel;

    private MapView mapView;
    private MaterialCardView cardDestinoAlcanzado;
    private MaterialCardView cardSinAcceso;
    private TextView tvSinAcceso;
    private FloatingActionButton fabCentrarMapa;
    private TextView tvMapaDestino;
    private TextView tvMapaDistancia;
    private TextView tvMapaUbicacion;
    private TextView tvMapaIndicacion;
    private MaterialButton btnIniciarRuta;
    private MaterialButton btnCancelarRuta;

    @Nullable
    private Marker marcadorUsuario;
    @Nullable
    private Marker marcadorDestino;
    @Nullable
    private Polyline lineaRuta;
    private boolean camaraCentradaInicial = false;
    private boolean rutaEncuadrada = false;
    private boolean permisoSolicitadoEnMapa = false;

    public MapaFragment() {
        // Constructor publico requerido por el FragmentManager.
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configurarOsmdroid();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_mapa, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mapView = view.findViewById(R.id.map_view);
        cardDestinoAlcanzado = view.findViewById(R.id.card_mapa_destino_alcanzado);
        cardSinAcceso = view.findViewById(R.id.card_mapa_sin_acceso);
        tvSinAcceso = view.findViewById(R.id.tv_mapa_sin_acceso);
        fabCentrarMapa = view.findViewById(R.id.fab_centrar_mapa);
        tvMapaDestino = view.findViewById(R.id.tv_mapa_destino);
        tvMapaDistancia = view.findViewById(R.id.tv_mapa_distancia);
        tvMapaUbicacion = view.findViewById(R.id.tv_mapa_ubicacion);
        tvMapaIndicacion = view.findViewById(R.id.tv_mapa_indicacion);
        btnIniciarRuta = view.findViewById(R.id.btn_mapa_iniciar_ruta);
        btnCancelarRuta = view.findViewById(R.id.btn_mapa_cancelar_ruta);

        inicializarMapa();

        rutaViewModel = new ViewModelProvider(requireActivity()).get(RutaViewModel.class);

        btnIniciarRuta.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                MainActivity main = (MainActivity) getActivity();
                if (!main.tienePermisoUbicacion()) {
                    main.solicitarPermisosUbicacion();
                    return;
                }
            }
            if (rutaViewModel.iniciarRuta()) {
                rutaEncuadrada = false;
                centrarMapaEnEstado(rutaViewModel.getEstadoRuta().getValue());
            }
        });
        btnCancelarRuta.setOnClickListener(v -> rutaViewModel.cancelarRuta());
        fabCentrarMapa.setOnClickListener(v ->
                centrarMapaEnEstado(rutaViewModel.getEstadoRuta().getValue()));

        observarViewModel(view);
    }

    private void configurarOsmdroid() {
        Context appCtx = requireContext().getApplicationContext();
        IConfigurationProvider config = Configuration.getInstance();
        config.load(appCtx, appCtx.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE));
        config.setUserAgentValue(appCtx.getPackageName());

        File osmBase = new File(appCtx.getCacheDir(), "osmdroid");
        config.setOsmdroidBasePath(osmBase);
        config.setOsmdroidTileCache(new File(osmBase, "tiles"));
    }

    private void inicializarMapa() {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(ZOOM_CAMPUS);
        mapView.getController().setCenter(new GeoPoint(CAMPUS_CENTRO_LAT, CAMPUS_CENTRO_LON));
    }

    private void observarViewModel(@NonNull View rootView) {
        rutaViewModel.getEstadoRuta().observe(getViewLifecycleOwner(), this::renderizarEstado);

        rutaViewModel.getMensajeEvento().observe(getViewLifecycleOwner(), mensaje -> {
            if (mensaje != null && !mensaje.isEmpty()) {
                Snackbar.make(rootView, mensaje, Snackbar.LENGTH_LONG).show();
                rutaViewModel.limpiarMensajeEvento();
            }
        });
    }

    private void renderizarEstado(@NonNull EstadoRuta estado) {
        actualizarPanelInferior(estado);
        actualizarCapasMapa(estado);

        if (!camaraCentradaInicial && (estado.isTieneUbicacion() || estado.getDestinoSeleccionado() != null)) {
            centrarMapaEnEstado(estado);
            camaraCentradaInicial = true;
        }
    }

    private void actualizarPanelInferior(@NonNull EstadoRuta estado) {
        LugarCampus destino = estado.getDestinoSeleccionado();
        if (destino != null) {
            tvMapaDestino.setText(destino.getNombre());
        } else {
            tvMapaDestino.setText(R.string.sin_destino_seleccionado);
        }

        if (destino != null && estado.isTieneUbicacion()) {
            tvMapaDistancia.setText(CalculadorRuta.formatearDistancia(estado.getDistanciaMetros()));
        } else {
            tvMapaDistancia.setText(R.string.distancia_no_disponible);
        }

        if (!estado.tieneAccesoUbicacion()) {
            tvMapaUbicacion.setText(R.string.ubicacion_no_disponible);
        } else if (estado.isTieneUbicacion()) {
            tvMapaUbicacion.setText(getString(
                    R.string.coordenadas_formato,
                    estado.getLatitudActual(),
                    estado.getLongitudActual()
            ));
        } else {
            tvMapaUbicacion.setText(R.string.ubicacion_obteniendo);
        }

        if (estado.isDestinoAlcanzado()) {
            tvMapaIndicacion.setText(R.string.destino_alcanzado);
        } else if (estado.getIndicacionRuta() != null && !estado.getIndicacionRuta().isEmpty()) {
            tvMapaIndicacion.setText(estado.getIndicacionRuta());
        } else if (destino != null) {
            tvMapaIndicacion.setText(R.string.ruta_lista_indicacion);
        } else {
            tvMapaIndicacion.setText(R.string.ruta_sin_indicacion);
        }

        cardDestinoAlcanzado.setVisibility(
                estado.isDestinoAlcanzado() ? View.VISIBLE : View.GONE);

        if (estado.getEstado() == Estado.SIN_ACCESO) {
            String aviso = estado.getMensajeEstado() != null
                    ? estado.getMensajeEstado()
                    : getString(R.string.aviso_sin_acceso_ubicacion);
            tvSinAcceso.setText(aviso);
            cardSinAcceso.setVisibility(View.VISIBLE);
        } else {
            cardSinAcceso.setVisibility(View.GONE);
        }

        boolean rutaActiva = estado.isRutaActiva();
        btnCancelarRuta.setVisibility(rutaActiva ? View.VISIBLE : View.GONE);
        btnIniciarRuta.setEnabled(!rutaActiva);
    }

    private void actualizarCapasMapa(@NonNull EstadoRuta estado) {
        if (mapView == null) {
            return;
        }

        if (estado.isTieneUbicacion()) {
            GeoPoint puntoUsuario = new GeoPoint(
                    estado.getLatitudActual(), estado.getLongitudActual());
            if (marcadorUsuario == null) {
                marcadorUsuario = new Marker(mapView);
                marcadorUsuario.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                marcadorUsuario.setTitle(getString(R.string.mapa_marcador_usuario));
                mapView.getOverlays().add(marcadorUsuario);
            }
            marcadorUsuario.setPosition(puntoUsuario);
        } else if (marcadorUsuario != null) {
            mapView.getOverlays().remove(marcadorUsuario);
            marcadorUsuario = null;
        }

        LugarCampus destino = estado.getDestinoSeleccionado();
        if (destino != null) {
            GeoPoint puntoDestino = new GeoPoint(destino.getLatitud(), destino.getLongitud());
            if (marcadorDestino == null) {
                marcadorDestino = new Marker(mapView);
                marcadorDestino.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                marcadorDestino.setIcon(ContextCompat.getDrawable(
                        requireContext(), R.drawable.ic_lugar_pin));
                mapView.getOverlays().add(marcadorDestino);
            }
            marcadorDestino.setTitle(destino.getNombre());
            marcadorDestino.setSnippet(destino.getDescripcion());
            marcadorDestino.setPosition(puntoDestino);
        } else if (marcadorDestino != null) {
            mapView.getOverlays().remove(marcadorDestino);
            marcadorDestino = null;
        }

        List<GeoPoint> puntosRuta = estado.getPuntosRuta();
        if (estado.isRutaActiva() && !puntosRuta.isEmpty()) {
            if (lineaRuta == null) {
                lineaRuta = new Polyline(mapView);
                lineaRuta.getOutlinePaint().setColor(
                        ContextCompat.getColor(requireContext(), R.color.color_secondary));
                lineaRuta.getOutlinePaint().setStrokeWidth(ANCHO_LINEA_RUTA);
                mapView.getOverlays().add(0, lineaRuta);
            }
            lineaRuta.setPoints(puntosRuta);
            if (!rutaEncuadrada && puntosRuta.size() >= 2) {
                rutaEncuadrada = true;
                encuadrarRuta(puntosRuta);
            }
        } else {
            rutaEncuadrada = false;
            if (lineaRuta != null) {
                mapView.getOverlays().remove(lineaRuta);
                lineaRuta = null;
            }
        }

        mapView.invalidate();
    }

    private void encuadrarRuta(@NonNull List<GeoPoint> puntosRuta) {
        if (mapView == null || puntosRuta.size() < 2) {
            return;
        }
        BoundingBox box = BoundingBox.fromGeoPoints(puntosRuta);
        mapView.post(() -> {
            if (mapView != null) {
                mapView.zoomToBoundingBox(box, true, 90);
            }
        });
    }

    private void centrarMapaEnEstado(@Nullable EstadoRuta estado) {
        if (mapView == null) {
            return;
        }
        if (estado != null && estado.isRutaActiva() && estado.getPuntosRuta().size() >= 2) {
            encuadrarRuta(estado.getPuntosRuta());
        } else if (estado != null && estado.getDestinoSeleccionado() != null) {
            LugarCampus destino = estado.getDestinoSeleccionado();
            GeoPoint puntoDestino = new GeoPoint(destino.getLatitud(), destino.getLongitud());
            if (estado.isTieneUbicacion()
                    && CalculadorRuta.calcularDistanciaMetros(
                    estado.getLatitudActual(), estado.getLongitudActual(),
                    destino.getLatitud(), destino.getLongitud()) <= 1500.0f) {
                GeoPoint puntoUsuario = new GeoPoint(
                        estado.getLatitudActual(), estado.getLongitudActual());
                BoundingBox box = BoundingBox.fromGeoPoints(
                        Arrays.asList(puntoUsuario, puntoDestino));
                mapView.post(() -> {
                    if (mapView != null) {
                        mapView.zoomToBoundingBox(box, true, 110);
                    }
                });
            } else {
                mapView.getController().animateTo(puntoDestino);
                mapView.getController().setZoom(ZOOM_CAMPUS);
            }
        } else if (estado != null && estado.isTieneUbicacion()) {
            mapView.getController().animateTo(
                    new GeoPoint(estado.getLatitudActual(), estado.getLongitudActual()));
            mapView.getController().setZoom(ZOOM_CAMPUS);
        } else {
            mapView.getController().animateTo(
                    new GeoPoint(CAMPUS_CENTRO_LAT, CAMPUS_CENTRO_LON));
            mapView.getController().setZoom(ZOOM_CAMPUS);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume();
        }
        if (!permisoSolicitadoEnMapa && getActivity() instanceof MainActivity) {
            MainActivity main = (MainActivity) getActivity();
            if (!main.tienePermisoUbicacion()) {
                permisoSolicitadoEnMapa = true;
                main.solicitarPermisosUbicacion();
            }
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mapView != null) {
            mapView.onPause();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (mapView != null) {
            mapView.onDetach();
            mapView = null;
        }
        marcadorUsuario = null;
        marcadorDestino = null;
        lineaRuta = null;
        camaraCentradaInicial = false;
    }
}
