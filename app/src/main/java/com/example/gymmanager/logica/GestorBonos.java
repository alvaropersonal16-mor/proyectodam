package com.example.gymmanager.logica;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Bono;
import com.example.gymmanager.modelo.EstadoBono;
import com.example.gymmanager.modelo.TipoBono;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SesionActual;

import java.time.LocalDate;
import java.util.List;

// Capa de datos/lógica: llamar desde un hilo secundario. No modifica reservas ni QR.
public final class GestorBonos {
    private GestorBonos() { }

    // Se llama dentro de la transacción de reserva, con el día local del dispositivo.
    // El mismo bono debe estar activo hoy y cubrir la clase (fin exclusivo).
    public static String comprobarBonoParaReserva(GymManagerDatabase bd, int idCliente,
                                                  LocalDate hoy, LocalDate fechaClase) {
        Bono activo = bd.bonoDao().obtenerActivo(idCliente, hoy.toString());
        if (activo == null) {
            if (obtenerEstado(bd, idCliente, hoy) == EstadoBono.CADUCADO) {
                return "Tu bono ha caducado. Contacta con administración para renovarlo.";
            }
            return "Necesitas un bono activo hoy para reservar. Contacta con administración.";
        }
        if (!cubreFecha(activo, fechaClase)) {
            return "Tu bono activo no cubre la fecha de esta clase.";
        }
        return null;
    }

    public static boolean cubreFecha(Bono bono, LocalDate fecha) {
        return bono != null && fecha != null
                && !fecha.isBefore(LocalDate.parse(bono.getFechaInicio()))
                && fecha.isBefore(LocalDate.parse(bono.getFechaFin()));
    }

    // Solo datos de consulta. El cliente no recibe ninguna operación de escritura.
    public static final class ConsultaCliente {
        public final EstadoBono estado;
        public final Bono bono;

        private ConsultaCliente(EstadoBono estado, Bono bono) {
            this.estado = estado;
            this.bono = bono;
        }
    }

    public static ConsultaCliente consultarMiBono(GymManagerDatabase bd, String token,
                                                  int idUsuario, LocalDate fecha) {
        return bd.runInTransaction(() -> {
            comprobarClienteAutenticado(bd, token, idUsuario);
            EstadoBono estado = obtenerEstado(bd, idUsuario, fecha);
            Bono bono;
            if (estado == EstadoBono.ACTIVO) {
                bono = bd.bonoDao().obtenerActivo(idUsuario, fecha.toString());
            } else if (estado == EstadoBono.CADUCADO) {
                bono = bd.bonoDao().obtenerUltimoCaducado(idUsuario, fecha.toString());
            } else {
                // Puede existir un primer bono que todavía no ha empezado.
                bono = bd.bonoDao().obtenerProximo(idUsuario, fecha.toString());
            }
            comprobarClienteAutenticado(bd, token, idUsuario);
            return new ConsultaCliente(estado, bono);
        });
    }

    public static LocalDate calcularUltimoDiaValido(Bono bono) {
        return LocalDate.parse(bono.getFechaFin()).minusDays(1);
    }

    private static void comprobarClienteAutenticado(GymManagerDatabase bd, String token, int idUsuario) {
        Usuario cliente = bd.usuarioDao().buscarPorId(idUsuario);
        if (!SesionActual.esValida(cliente, token) || cliente.getEsAdministrador()) {
            throw new SecurityException("Se necesita la sesión del propio cliente");
        }
    }

    // La ficha confirma un bono concreto. Una segunda petición con el mismo historial
    // se rechaza, incluso si procede de otra instancia de la pantalla.
    public static long guardarDesdeFicha(GymManagerDatabase bd, String token, int idAdministrador,
                                         int idCliente, long idUltimoConfirmado, TipoBono tipo,
                                         LocalDate fecha, long importeCentimos) {
        return bd.runInTransaction(() -> {
            comprobarAdministradorYCliente(bd, token, idAdministrador, idCliente);
            Bono ultimo = bd.bonoDao().obtenerUltimo(idCliente);
            long idActual = ultimo == null ? 0 : ultimo.getIdBono();
            if (idActual != idUltimoConfirmado) {
                throw new IllegalArgumentException("Los bonos han cambiado. Vuelve a consultar la ficha");
            }
            return ultimo == null
                    ? asignar(bd, token, idAdministrador, idCliente, tipo, fecha, importeCentimos)
                    : renovar(bd, token, idAdministrador, idCliente, tipo, fecha, importeCentimos);
        });
    }

    public static long asignar(GymManagerDatabase bd, String token, int idAdministrador,
                               int idCliente, TipoBono tipo, LocalDate inicio, long importeCentimos) {
        return bd.runInTransaction(() -> {
            comprobarAdministradorYCliente(bd, token, idAdministrador, idCliente);
            Bono ultimo = bd.bonoDao().obtenerUltimo(idCliente);
            if (inicio == null || (ultimo != null && inicio.isBefore(LocalDate.parse(ultimo.getFechaFin())))) {
                throw new IllegalArgumentException("El inicio no puede solaparse con el historial");
            }
            return bd.bonoDao().insertar(crearBono(idCliente, tipo, inicio, importeCentimos));
        });
    }

    // Cada renovación añade una fila: nunca sustituye fechas o pagos anteriores.
    public static long renovar(GymManagerDatabase bd, String token, int idAdministrador,
                               int idCliente, TipoBono tipo, LocalDate fecha, long importeCentimos) {
        return bd.runInTransaction(() -> {
            comprobarAdministradorYCliente(bd, token, idAdministrador, idCliente);
            Bono ultimo = bd.bonoDao().obtenerUltimo(idCliente);
            if (ultimo == null) {
                throw new IllegalArgumentException("El cliente no tiene un bono que renovar");
            }
            LocalDate inicio = calcularInicioRenovacion(ultimo, fecha);
            return bd.bonoDao().insertar(crearBono(idCliente, tipo, inicio, importeCentimos));
        });
    }

    public static LocalDate calcularInicioRenovacion(Bono ultimo, LocalDate fecha) {
        if (ultimo == null || fecha == null) {
            throw new IllegalArgumentException("Se necesitan el bono anterior y la fecha");
        }
        LocalDate finAnterior = LocalDate.parse(ultimo.getFechaFin());
        return fecha.isBefore(finAnterior) ? finAnterior : fecha;
    }

    // Fechas ISO limitadas a los años de cuatro cifras para las comparaciones SQLite.
    public static Bono crearBono(int idCliente, TipoBono tipo, LocalDate inicio, long importeCentimos) {
        if (idCliente <= 0 || tipo == null || inicio == null || importeCentimos < 0) {
            throw new IllegalArgumentException("Cliente, tipo, fecha o importe no válidos");
        }
        LocalDate fin = tipo.calcularFin(inicio);
        if (inicio.getYear() < 1 || fin.getYear() > 9999) {
            throw new IllegalArgumentException("Las fechas deben estar entre los años 1 y 9999");
        }
        Bono bono = new Bono();
        bono.setIdUsuario(idCliente);
        bono.setTipo(tipo);
        bono.setFechaInicio(inicio.toString());
        bono.setFechaFin(fin.toString());
        bono.setImportePagadoCentimos(importeCentimos);
        return bono;
    }

    // Consultas internas: los futuros puntos de entrada de pantalla deberán controlar su sesión.
    public static Bono obtenerUltimo(GymManagerDatabase bd, int idCliente) {
        return bd.bonoDao().obtenerUltimo(idCliente);
    }

    public static List<Bono> obtenerHistorial(GymManagerDatabase bd, int idCliente) {
        return bd.bonoDao().obtenerHistorial(idCliente);
    }

    public static EstadoBono obtenerEstadoActual(GymManagerDatabase bd, int idCliente) {
        return obtenerEstado(bd, idCliente, LocalDate.now());
    }

    public static EstadoBono obtenerEstado(GymManagerDatabase bd, int idCliente, LocalDate fecha) {
        if (fecha == null || fecha.getYear() < 1 || fecha.getYear() > 9999) {
            throw new IllegalArgumentException("Fecha de consulta no válida");
        }
        return bd.runInTransaction(() -> {
            if (bd.bonoDao().obtenerActivo(idCliente, fecha.toString()) != null) {
                return EstadoBono.ACTIVO;
            }
            return bd.bonoDao().tieneBonosCaducados(idCliente, fecha.toString())
                    ? EstadoBono.CADUCADO : EstadoBono.SIN_BONO;
        });
    }

    private static void comprobarAdministradorYCliente(GymManagerDatabase bd, String token,
                                                        int idAdministrador, int idCliente) {
        Usuario administrador = bd.usuarioDao().buscarPorId(idAdministrador);
        if (administrador == null || !administrador.getEsAdministrador()
                || !SesionActual.esValida(administrador, token)) {
            throw new SecurityException("Se necesita una sesión de administrador activa");
        }
        Usuario cliente = bd.usuarioDao().buscarPorId(idCliente);
        if (cliente == null || cliente.getEsAdministrador() || !cliente.estaActiva()) {
            throw new IllegalArgumentException("Se necesita un cliente activo");
        }
    }
}
