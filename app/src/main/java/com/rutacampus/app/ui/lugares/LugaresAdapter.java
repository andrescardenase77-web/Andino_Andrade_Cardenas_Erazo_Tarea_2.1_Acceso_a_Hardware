package com.rutacampus.app.ui.lugares;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.rutacampus.app.R;
import com.rutacampus.app.model.LugarCampus;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter de la lista de lugares del campus.
 *
 * Mantiene el indice del destino activo para resaltar visualmente la tarjeta
 * seleccionada y notificar la eleccion a quien lo escuche.
 */
public class LugaresAdapter extends RecyclerView.Adapter<LugaresAdapter.LugarViewHolder> {

    public interface OnLugarClickListener {
        void onLugarClick(@NonNull LugarCampus lugar, int posicion);
    }

    private final List<LugarCampus> lugares;
    private final OnLugarClickListener listener;
    private int posicionSeleccionada = RecyclerView.NO_POSITION;

    public LugaresAdapter(@NonNull List<LugarCampus> lugares,
                          @NonNull OnLugarClickListener listener) {
        this.lugares = new ArrayList<>(lugares);
        this.listener = listener;
    }

    @NonNull
    @Override
    public LugarViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View vista = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_lugar, parent, false);
        return new LugarViewHolder(vista);
    }

    @Override
    public void onBindViewHolder(@NonNull LugarViewHolder holder, int position) {
        LugarCampus lugar = lugares.get(position);
        Context contexto = holder.itemView.getContext();

        holder.tvNombre.setText(lugar.getNombre());
        holder.tvDescripcion.setText(lugar.getDescripcion());
        holder.tvCoordenadas.setText(contexto.getString(
                R.string.lugares_coordenadas,
                lugar.getLatitud(),
                lugar.getLongitud()));
        holder.ivIcono.setContentDescription(contexto.getString(
                R.string.lugares_icono_contenido,
                lugar.getNombre()));

        boolean seleccionado = position == posicionSeleccionada;
        aplicarEstadoSeleccion(holder, contexto, seleccionado);

        holder.card.setOnClickListener(v -> {
            int posicion = holder.getAdapterPosition();
            if (listener != null && posicion != RecyclerView.NO_POSITION) {
                listener.onLugarClick(lugar, posicion);
            }
        });
    }

    private void aplicarEstadoSeleccion(@NonNull LugarViewHolder holder,
                                        @NonNull Context contexto,
                                        boolean seleccionado) {
        holder.card.setStrokeWidth(seleccionado ? dp(contexto, 2) : 0);
        holder.card.setStrokeColor(ContextCompat.getColor(contexto, R.color.color_primary));
        holder.card.setCardElevation(dp(contexto, seleccionado ? 4 : 1));

        holder.layoutIcono.setBackgroundResource(seleccionado
                ? R.drawable.bg_item_lugar_icono_activo
                : R.drawable.bg_item_lugar_icono);

        holder.ivCheck.setVisibility(seleccionado ? View.VISIBLE : View.GONE);

        int colorNombre = seleccionado
                ? R.color.color_primary
                : R.color.color_text_primary;
        holder.tvNombre.setTextColor(ContextCompat.getColor(contexto, colorNombre));
    }

    @Override
    public int getItemCount() {
        return lugares.size();
    }

    /**
     * Marca como activo el lugar en la posicion indicada y refresca la tarjeta
     * anterior para quitar el resaltado. Usa RecyclerView.NO_POSITION para limpiar.
     */
    public void setPosicionSeleccionada(int posicion) {
        int anterior = posicionSeleccionada;
        posicionSeleccionada = posicion;

        if (anterior != RecyclerView.NO_POSITION) {
            notifyItemChanged(anterior);
        }
        if (posicionSeleccionada != RecyclerView.NO_POSITION) {
            notifyItemChanged(posicionSeleccionada);
        }
    }

    public int getPosicionSeleccionada() {
        return posicionSeleccionada;
    }

    public LugarCampus getLugarSeleccionado() {
        if (posicionSeleccionada == RecyclerView.NO_POSITION) {
            return null;
        }
        return lugares.get(posicionSeleccionada);
    }

    /**
     * Restaura la seleccion a partir del id del lugar. Devuelve la posicion
     * encontrada o RecyclerView.NO_POSITION si el id no pertenece al catalogo.
     */
    public int seleccionarPorId(int idLugar) {
        for (int i = 0; i < lugares.size(); i++) {
            if (lugares.get(i).getId() == idLugar) {
                setPosicionSeleccionada(i);
                return i;
            }
        }
        return RecyclerView.NO_POSITION;
    }

    private static int dp(@NonNull Context contexto, int valor) {
        return Math.round(valor * contexto.getResources().getDisplayMetrics().density);
    }

    static class LugarViewHolder extends RecyclerView.ViewHolder {

        final MaterialCardView card;
        final View layoutIcono;
        final ImageView ivIcono;
        final ImageView ivCheck;
        final TextView tvNombre;
        final TextView tvDescripcion;
        final TextView tvCoordenadas;

        LugarViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card_lugar);
            layoutIcono = itemView.findViewById(R.id.layout_icono_lugar);
            ivIcono = itemView.findViewById(R.id.iv_icono_lugar);
            ivCheck = itemView.findViewById(R.id.iv_lugar_check);
            tvNombre = itemView.findViewById(R.id.tv_nombre_lugar);
            tvDescripcion = itemView.findViewById(R.id.tv_descripcion_lugar);
            tvCoordenadas = itemView.findViewById(R.id.tv_coordenadas_lugar);
        }
    }
}
