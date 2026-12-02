package com.rutacampus.app.ui.inicio;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.snackbar.Snackbar;
import com.rutacampus.app.MainActivity;
import com.rutacampus.app.R;
import com.rutacampus.app.model.EstadoRuta;
import com.rutacampus.app.model.EstadoRuta.Estado;
import com.rutacampus.app.model.LugarCampus;
import com.rutacampus.app.service.CalculadorRuta;
import com.rutacampus.app.viewmodel.RutaViewModel;

/**
 * Pestana "Inicio": muestra ubicacion actual, destino seleccionado,
 * distancia aproximada, indicacion de ruta y permite iniciar o cancelar
 * la navegacion GPS.
 */
public class InicioFragment extends Fragment {

    private RutaViewModel rutaViewModel;

    private TextView tvEstadoNavegacion;
    private MaterialCardView cardDestinoAlcanzado;
    private MaterialCardView cardAlertaUbicacion;
    private TextView tvAlertaUbicacion;
    private TextView tvUbicacionActual;
    private TextView tvDestinoSeleccionado;
    private TextView tvDestinoDescripcion;
    private TextView tvDistanciaAproximada;
    private TextView tvRutaASeguir;
    private MaterialButton btnIniciarRuta;
    private MaterialButton btnCancelarRuta;
    private MaterialButton btnIrLugares;
    private MaterialButton btnVerMapa;

    public InicioFragment() {
        // Constructor publico requerido por el FragmentManager.
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_inicio, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvEstadoNavegacion = view.findViewById(R.id.tv_estado_navegacion);
        cardDestinoAlcanzado = view.findViewById(R.id.card_destino_alcanzado);
        cardAlertaUbicacion = view.findViewById(R.id.card_alerta_ubicacion);
        tvAlertaUbicacion = view.findViewById(R.id.tv_alerta_ubicacion);
        tvUbicacionActual = view.findViewById(R.id.tv_ubicacion_actual);
        tvDestinoSeleccionado = view.findViewById(R.id.tv_destino_seleccionado);
        tvDestinoDescripcion = view.findViewById(R.id.tv_destino_descripcion);
        tvDistanciaAproximada = view.findViewById(R.id.tv_distancia_aproximada);
        tvRutaASeguir = view.findViewById(R.id.tv_ruta_a_seguir);
        btnIniciarRuta = view.findViewById(R.id.btn_iniciar_ruta);
        btnCancelarRuta = view.findViewById(R.id.btn_cancelar_ruta);
        btnIrLugares = view.findViewById(R.id.btn_ir_lugares);
        btnVerMapa = view.findViewById(R.id.btn_ver_mapa);

        rutaViewModel = new ViewModelProvider(requireActivity()).get(RutaViewModel.class);

        btnIniciarRuta.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                MainActivity main = (MainActivity) getActivity();
                if (!main.tienePermisoUbicacion()) {
                    main.solicitarPermisosUbicacion();
                    return;
                }
            }
            rutaViewModel.iniciarRuta();
        });
        btnCancelarRuta.setOnClickListener(v -> rutaViewModel.cancelarRuta());
        btnIrLugares.setOnClickListener(v -> navegarAPestana(R.id.nav_lugares));
        btnVerMapa.setOnClickListener(v -> navegarAPestana(R.id.nav_mapa));

        observarViewModel(view);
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
        actualizarUbicacionActual(estado);
        actualizarDestino(estado.getDestinoSeleccionado());
        actualizarDistanciaYIndicacion(estado);
        actualizarAlertasYControles(estado);
    }

    private void actualizarUbicacionActual(@NonNull EstadoRuta estado) {
        if (!estado.tieneAccesoUbicacion()) {
            tvUbicacionActual.setText(R.string.ubicacion_no_disponible);
        } else if (estado.isTieneUbicacion()) {
            tvUbicacionActual.setText(getString(
                    R.string.coordenadas_formato,
                    estado.getLatitudActual(),
                    estado.getLongitudActual()
            ));
        } else {
            tvUbicacionActual.setText(R.string.ubicacion_obteniendo);
        }
    }

    private void actualizarDestino(@Nullable LugarCampus destino) {
        if (destino == null) {
            tvDestinoSeleccionado.setText(R.string.sin_destino_seleccionado);
            tvDestinoDescripcion.setText(R.string.destino_sin_descripcion);
        } else {
            tvDestinoSeleccionado.setText(destino.getNombre());
            tvDestinoDescripcion.setText(destino.getDescripcion());
        }
    }

    private void actualizarDistanciaYIndicacion(@NonNull EstadoRuta estado) {
        if (estado.getDestinoSeleccionado() != null && estado.isTieneUbicacion()) {
            tvDistanciaAproximada.setText(
                    CalculadorRuta.formatearDistancia(estado.getDistanciaMetros()));
        } else {
            tvDistanciaAproximada.setText(R.string.distancia_no_disponible);
        }

        if (estado.isDestinoAlcanzado()) {
            tvRutaASeguir.setText(R.string.ruta_alcanzada_detalle);
        } else if (estado.getIndicacionRuta() != null && !estado.getIndicacionRuta().isEmpty()) {
            tvRutaASeguir.setText(estado.getIndicacionRuta());
        } else if (estado.getDestinoSeleccionado() != null) {
            tvRutaASeguir.setText(R.string.ruta_lista_indicacion);
        } else {
            tvRutaASeguir.setText(R.string.ruta_sin_indicacion);
        }
    }

    private void actualizarAlertasYControles(@NonNull EstadoRuta estado) {
        Estado tipoEstado = estado.getEstado();

        cardDestinoAlcanzado.setVisibility(
                estado.isDestinoAlcanzado() ? View.VISIBLE : View.GONE);

        if (tipoEstado == Estado.SIN_ACCESO) {
            String mensaje = estado.getMensajeEstado() != null
                    ? estado.getMensajeEstado()
                    : getString(R.string.aviso_sin_acceso_ubicacion);
            tvAlertaUbicacion.setText(mensaje);
            cardAlertaUbicacion.setVisibility(View.VISIBLE);
        } else {
            cardAlertaUbicacion.setVisibility(View.GONE);
        }

        switch (tipoEstado) {
            case EN_RUTA:
                tvEstadoNavegacion.setText(R.string.estado_en_ruta);
                break;
            case DESTINO_ALCANZADO:
                tvEstadoNavegacion.setText(R.string.destino_alcanzado);
                break;
            case LISTO:
                tvEstadoNavegacion.setText(R.string.estado_listo);
                break;
            case SIN_ACCESO:
                tvEstadoNavegacion.setText(R.string.estado_sin_acceso);
                break;
            case SIN_DESTINO:
            default:
                tvEstadoNavegacion.setText(R.string.estado_sin_destino);
                break;
        }

        boolean rutaActiva = estado.isRutaActiva();
        btnCancelarRuta.setVisibility(rutaActiva ? View.VISIBLE : View.GONE);
        btnIniciarRuta.setEnabled(!rutaActiva);
    }

    private void navegarAPestana(int itemId) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).navegarAPestana(itemId);
        }
    }
}
