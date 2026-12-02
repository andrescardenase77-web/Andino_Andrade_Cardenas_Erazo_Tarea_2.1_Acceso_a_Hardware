package com.rutacampus.app.ui.lugares;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.rutacampus.app.MainActivity;
import com.rutacampus.app.R;
import com.rutacampus.app.data.LugaresCampusData;
import com.rutacampus.app.model.LugarCampus;
import com.rutacampus.app.viewmodel.RutaViewModel;

import java.util.List;

/**
 * Pestana "Lugares": muestra el catalogo de destinos del campus y permite
 * seleccionar uno. La seleccion se refleja visualmente y se notifica al
 * componente interesado (RutaViewModel o la Activity contenedora).
 */
public class LugaresFragment extends Fragment {

    /**
     * Punto de integracion con el resto del equipo: cualquier Activity o
     * Fragment padre que implemente esta interfaz recibira el destino elegido.
     */
    public interface OnDestinoSeleccionadoListener {
        void onDestinoSeleccionado(@NonNull LugarCampus lugar);
    }

    private static final String ESTADO_DESTINO_ID = "estado_destino_id";
    private static final int ID_INVALIDO = -1;

    private RecyclerView rvLugares;
    private TextView tvDestinoActual;
    private TextView tvContador;
    private LugaresAdapter adapter;

    private LugarCampus destinoSeleccionado;
    private OnDestinoSeleccionadoListener listener;
    private RutaViewModel rutaViewModel;

    public LugaresFragment() {
        // Constructor publico requerido por el FragmentManager.
    }

    public static LugaresFragment newInstance() {
        return new LugaresFragment();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_lugares, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        rvLugares = view.findViewById(R.id.rv_lugares);
        tvDestinoActual = view.findViewById(R.id.tv_destino_actual);
        tvContador = view.findViewById(R.id.tv_lugares_contador);

        ubicarListenerDeIntegracion();

        List<LugarCampus> lugares = LugaresCampusData.getLugares();
        tvContador.setText(getString(R.string.lugares_contador, lugares.size()));

        adapter = new LugaresAdapter(lugares, (lugar, posicion) ->
                seleccionarDestino(lugar, posicion));

        rvLugares.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvLugares.setHasFixedSize(true);
        rvLugares.setAdapter(adapter);

        if (savedInstanceState != null) {
            restaurarDestino(savedInstanceState.getInt(ESTADO_DESTINO_ID, ID_INVALIDO));
        }

        actualizarResumenDestino();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (destinoSeleccionado != null) {
            outState.putInt(ESTADO_DESTINO_ID, destinoSeleccionado.getId());
        }
    }

    /**
     * Enlaza el destino seleccionado con RutaViewModel compartido (LiveData)
     * y mantiene compatibilidad con OnDestinoSeleccionadoListener si existe.
     */
    private void ubicarListenerDeIntegracion() {
        Fragment padre = getParentFragment();
        if (padre instanceof OnDestinoSeleccionadoListener) {
            listener = (OnDestinoSeleccionadoListener) padre;
        } else if (requireActivity() instanceof OnDestinoSeleccionadoListener) {
            listener = (OnDestinoSeleccionadoListener) requireActivity();
        }

        rutaViewModel = new ViewModelProvider(requireActivity()).get(RutaViewModel.class);
        rutaViewModel.getDestinoSeleccionado().observe(getViewLifecycleOwner(), this::reflejarDestino);
        rutaViewModel.getMensajeEvento().observe(getViewLifecycleOwner(), mensaje -> {
            if (mensaje != null && !mensaje.isEmpty() && rvLugares != null) {
                Snackbar.make(rvLugares, mensaje, Snackbar.LENGTH_LONG).show();
                rutaViewModel.limpiarMensajeEvento();
            }
        });
    }

    private void reflejarDestino(@Nullable LugarCampus lugar) {
        destinoSeleccionado = lugar;
        if (adapter != null) {
            if (lugar != null) {
                adapter.seleccionarPorId(lugar.getId());
            } else {
                adapter.setPosicionSeleccionada(RecyclerView.NO_POSITION);
            }
        }
        if (tvDestinoActual != null) {
            actualizarResumenDestino();
        }
    }

    private void seleccionarDestino(@NonNull LugarCampus lugar, int posicion) {
        if (rutaViewModel != null) {
            rutaViewModel.seleccionarDestino(lugar);
            LugarCampus vigente = rutaViewModel.getDestinoSeleccionado().getValue();
            if (lugar.equals(vigente)) {
                if (listener != null) {
                    listener.onDestinoSeleccionado(lugar);
                }
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).navegarAPestana(R.id.nav_mapa);
                }
            }
            return;
        }
        adapter.setPosicionSeleccionada(posicion);
        destinoSeleccionado = lugar;
        actualizarResumenDestino();
        notificarDestinoSeleccionado(lugar);
    }

    private void notificarDestinoSeleccionado(@NonNull LugarCampus lugar) {
        if (listener != null) {
            listener.onDestinoSeleccionado(lugar);
        }
    }

    private void actualizarResumenDestino() {
        if (destinoSeleccionado == null) {
            tvDestinoActual.setText(R.string.lugares_sin_destino);
            tvDestinoActual.setTextColor(
                    requireContext().getColor(R.color.color_text_primary));
        } else {
            tvDestinoActual.setText(getString(
                    R.string.lugares_destino_actual, destinoSeleccionado.getNombre()));
            tvDestinoActual.setTextColor(
                    requireContext().getColor(R.color.color_primary));
        }
    }

    private void restaurarDestino(int idLugar) {
        if (idLugar == ID_INVALIDO) {
            return;
        }
        int posicion = adapter.seleccionarPorId(idLugar);
        if (posicion != RecyclerView.NO_POSITION) {
            destinoSeleccionado = adapter.getLugarSeleccionado();
        }
    }

    /**
     * Regla de negocio #4: el usuario debe elegir un destino antes de iniciar
     * la navegacion. InicioFragment/MapaFragment (Uriel) deben consultar este
     * metodo antes de arrancar una ruta; si no hay destino se muestra el aviso.
     */
    public boolean validarDestinoAntesDeIniciar() {
        if (destinoSeleccionado != null) {
            return true;
        }
        if (rvLugares != null) {
            Snackbar.make(rvLugares,
                    R.string.seleccionar_destino_primero,
                    Snackbar.LENGTH_LONG).show();
        }
        return false;
    }

    public boolean hayDestinoSeleccionado() {
        return destinoSeleccionado != null;
    }

    @Nullable
    public LugarCampus getDestinoSeleccionado() {
        return destinoSeleccionado;
    }

    public void limpiarDestinoSeleccionado() {
        destinoSeleccionado = null;
        if (adapter != null) {
            adapter.setPosicionSeleccionada(RecyclerView.NO_POSITION);
        }
        if (tvDestinoActual != null) {
            actualizarResumenDestino();
        }
    }
}
