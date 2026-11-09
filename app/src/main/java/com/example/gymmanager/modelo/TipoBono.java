package com.example.gymmanager.modelo;

import java.time.LocalDate;

public enum TipoBono {
    DIEZ_DIAS, MENSUAL, TRIMESTRAL, ANUAL;

    // Fin exclusivo: el día indicado ya no está cubierto por el bono.
    public LocalDate calcularFin(LocalDate inicio) {
        switch (this) {
            case DIEZ_DIAS: return inicio.plusDays(10);
            case MENSUAL: return inicio.plusMonths(1);
            case TRIMESTRAL: return inicio.plusMonths(3);
            case ANUAL: return inicio.plusYears(1);
            default: throw new IllegalStateException("Tipo de bono desconocido");
        }
    }
}
