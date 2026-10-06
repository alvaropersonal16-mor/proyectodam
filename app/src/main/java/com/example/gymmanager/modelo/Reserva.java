package com.example.gymmanager.modelo;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "reservas",
        foreignKeys = {
                @ForeignKey(
                        entity = Usuario.class,
                        parentColumns = "idUsuario",
                        childColumns = "idUsuario"
                ),
                @ForeignKey(
                        entity = Clase.class,
                        parentColumns = "idClase",
                        childColumns = "idClase",
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index(value = {"idUsuario", "idClase"}, unique = true),
                @Index(value = {"idClase"})
        }
)
public class Reserva {

    @PrimaryKey(autoGenerate = true)
    private int idReserva;
    private int idUsuario;
    private int idClase;

    public int getIdReserva() {
        return idReserva;
    }

    public void setIdReserva(int idReserva) {
        this.idReserva = idReserva;
    }

    public int getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(int idUsuario) {
        this.idUsuario = idUsuario;
    }

    public int getIdClase() {
        return idClase;
    }

    public void setIdClase(int idClase) {
        this.idClase = idClase;
    }
}
