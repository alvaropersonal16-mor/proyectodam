package com.example.gymmanager.logica;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Acceso;
import com.example.gymmanager.modelo.EstadoBono;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SesionActual;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

// Solo se llama desde un hilo secundario. Una denegación no altera la presencia del cliente.
public final class GestorAccesos {
    private GestorAccesos() { }

    public static final class Resultado {
        public final boolean permitido;
        public final boolean sesionValida;
        public final String motivo;
        public final Acceso movimiento;

        private Resultado(boolean permitido, boolean sesionValida, String motivo, Acceso movimiento) {
            this.permitido = permitido;
            this.sesionValida = sesionValida;
            this.motivo = motivo;
            this.movimiento = movimiento;
        }
    }

    public static Resultado registrar(GymManagerDatabase bd, int administrador, String token,
                                      String codigoQr, String idLectura) {
        return registrarConHora(bd, administrador, token, codigoQr, idLectura, null);
    }

    public static Resultado registrar(GymManagerDatabase bd, int administrador, String token,
                                      String codigoQr, String idLectura, long ahora) {
        return registrarConHora(bd, administrador, token, codigoQr, idLectura, ahora);
    }

    private static Resultado registrarConHora(GymManagerDatabase bd, int administrador, String token,
                                               String codigoQr, String idLectura, Long horaPrueba) {
        return bd.runInTransaction(() -> {
            // cerrar() no puede intercalarse entre comprobar el token e insertar el movimiento.
            synchronized (SesionActual.class) {
                Usuario admin = bd.usuarioDao().buscarPorId(administrador);
                if (!SesionActual.esValida(admin, token) || !admin.getEsAdministrador()) {
                    return new Resultado(false, false, "Se necesita una sesión de administrador activa.", null);
                }
                if (!CodigoQr.esCodigoValido(codigoQr) || !esIdLecturaValido(idLectura)) {
                    return denegar("QR o lectura no válidos.");
                }
                Usuario cliente = bd.usuarioDao().buscarPorCodigoQr(codigoQr);
                if (cliente == null || cliente.getEsAdministrador()) {
                    return denegar("El QR no corresponde a un cliente registrado.");
                }
                if (!cliente.estaActiva()) return denegar("La cuenta del cliente no está aprobada.");
                long ahora = horaPrueba == null ? System.currentTimeMillis() : horaPrueba;
                LocalDate hoy = Instant.ofEpochMilli(ahora).atZone(ZoneId.systemDefault()).toLocalDate();
                if (GestorBonos.obtenerEstado(bd, cliente.getIdUsuario(), hoy) != EstadoBono.ACTIVO) {
                    return denegar("El cliente no tiene un bono activo hoy.");
                }
                Acceso repetido = bd.accesoDao().buscarPorLectura(idLectura);
                if (repetido != null) {
                    if (repetido.idUsuario != cliente.getIdUsuario()) return denegar("Lectura ya utilizada.");
                    return new Resultado(true, true, "Movimiento ya registrado.", repetido);
                }
                Acceso ultimo = bd.accesoDao().obtenerUltimo(cliente.getIdUsuario());
                Acceso acceso = new Acceso();
                acceso.idUsuario = cliente.getIdUsuario();
                acceso.tipo = ultimo == null || Acceso.SALIDA.equals(ultimo.tipo) ? Acceso.ENTRADA : Acceso.SALIDA;
                acceso.fechaHoraMillis = ahora;
                acceso.idLectura = idLectura;
                acceso.idAcceso = bd.accesoDao().insertar(acceso);
                return new Resultado(true, true, "Movimiento registrado.", acceso);
            }
        });
    }

    private static boolean esIdLecturaValido(String lectura) {
        if (lectura == null) return false;
        try { return java.util.UUID.fromString(lectura).toString().equals(lectura); }
        catch (IllegalArgumentException error) { return false; }
    }

    private static Resultado denegar(String motivo) {
        return new Resultado(false, true, motivo, null);
    }
}
