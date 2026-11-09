package com.example.gymmanager.modelo;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

// Cada fila representa un paso permitido por el torno simulado. No guarda el QR.
@Entity(tableName = "accesos",
        foreignKeys = @ForeignKey(entity = Usuario.class, parentColumns = "idUsuario",
                childColumns = "idUsuario"),
        indices = {@Index("idUsuario"), @Index(value = "idLectura", unique = true)})
public class Acceso {
    public static final String ENTRADA = "ENTRADA";
    public static final String SALIDA = "SALIDA";

    @PrimaryKey(autoGenerate = true)
    public long idAcceso;
    public int idUsuario;
    @NonNull public String tipo = ENTRADA;
    public long fechaHoraMillis;
    // Identifica un intento, para que repetir su entrega no registre otro paso.
    @NonNull public String idLectura = "";
}
