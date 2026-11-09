package com.example.gymmanager.logica;

import com.example.gymmanager.modelo.Bono;
import com.example.gymmanager.modelo.TipoBono;
import org.junit.Test;
import java.time.LocalDate;
import static org.junit.Assert.*;

public class CoberturaBonoTest {
    private final LocalDate inicio = LocalDate.of(2026, 12, 26);
    private final Bono bono = GestorBonos.crearBono(1, TipoBono.DIEZ_DIAS, inicio, 0);

    @Test public void incluyeInicioYUltimoDiaAunqueCambieElAnio() {
        assertTrue(GestorBonos.cubreFecha(bono, inicio));
        assertTrue(GestorBonos.cubreFecha(bono, LocalDate.of(2027, 1, 4)));
    }

    @Test public void excluyeFinYDiasPosteriores() {
        assertFalse(GestorBonos.cubreFecha(bono, LocalDate.of(2027, 1, 5)));
        assertFalse(GestorBonos.cubreFecha(bono, LocalDate.of(2027, 1, 6)));
    }

    @Test public void excluyeFechasAnterioresAlInicio() {
        assertFalse(GestorBonos.cubreFecha(bono, inicio.minusDays(1)));
    }

    @Test public void sinBonoOFechaNoHayCobertura() {
        assertFalse(GestorBonos.cubreFecha(null, inicio));
        assertFalse(GestorBonos.cubreFecha(bono, null));
    }
}
