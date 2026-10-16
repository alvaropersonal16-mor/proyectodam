package com.example.gymmanager.modelo;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "usuarios", indices = {
        @Index(value = {"email"}, unique = true),
        @Index(value = {"codigoQr"}, unique = true)
})
public class Usuario {

    @PrimaryKey(autoGenerate = true)
    private int idUsuario;
    private String nombre;
    private String email;
    private String telefono;
    private String contrasenaHash;
    private String salContrasena;
    private boolean esAdministrador;
    // Texto del QR personal (gymmanager:qr:UUID). Se genera una sola vez y no cambia.
    private String codigoQr;

    public int getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(int idUsuario) {
        this.idUsuario = idUsuario;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getContrasenaHash() {
        return contrasenaHash;
    }

    public void setContrasenaHash(String contrasenaHash) {
        this.contrasenaHash = contrasenaHash;
    }

    public String getSalContrasena() {
        return salContrasena;
    }

    public void setSalContrasena(String salContrasena) {
        this.salContrasena = salContrasena;
    }

    public boolean getEsAdministrador() {
        return esAdministrador;
    }

    public void setEsAdministrador(boolean esAdministrador) {
        this.esAdministrador = esAdministrador;
    }

    public String getCodigoQr() {
        return codigoQr;
    }

    public void setCodigoQr(String codigoQr) {
        this.codigoQr = codigoQr;
    }
}
