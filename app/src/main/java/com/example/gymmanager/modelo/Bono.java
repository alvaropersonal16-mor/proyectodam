package com.example.gymmanager.modelo;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "bonos",
        foreignKeys = @ForeignKey(entity = Usuario.class, parentColumns = "idUsuario",
                childColumns = "idUsuario"),
        indices = @Index("idUsuario"))
public class Bono {
    @PrimaryKey(autoGenerate = true)
    private long idBono;
    private int idUsuario;
    // Room guarda el nombre del enum como TEXT.
    @NonNull
    private TipoBono tipo = TipoBono.DIEZ_DIAS;
    // ISO yyyy-MM-dd permite ordenar y comparar fechas en SQLite sin convertidores.
    @NonNull
    private String fechaInicio = "";
    @NonNull
    private String fechaFin = "";
    private long importePagadoCentimos;

    public long getIdBono() { return idBono; }
    public void setIdBono(long idBono) { this.idBono = idBono; }
    public int getIdUsuario() { return idUsuario; }
    public void setIdUsuario(int idUsuario) { this.idUsuario = idUsuario; }
    @NonNull public TipoBono getTipo() { return tipo; }
    public void setTipo(@NonNull TipoBono tipo) { this.tipo = tipo; }
    @NonNull public String getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(@NonNull String fechaInicio) { this.fechaInicio = fechaInicio; }
    @NonNull public String getFechaFin() { return fechaFin; }
    public void setFechaFin(@NonNull String fechaFin) { this.fechaFin = fechaFin; }
    public long getImportePagadoCentimos() { return importePagadoCentimos; }
    public void setImportePagadoCentimos(long importe) { importePagadoCentimos = importe; }
}
