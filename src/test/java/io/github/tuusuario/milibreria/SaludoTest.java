package io.github.tuusuario.milibreria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SaludoTest {

  @Test
  void saluda() {
    assertEquals("¡Hola, Ana!", Saludo.para(" Ana "));
  }

  @Test
  void rechazaUnNombreVacio() {
    assertThrows(IllegalArgumentException.class, () -> Saludo.para(" "));
    assertThrows(NullPointerException.class, () -> Saludo.para(null));
  }
}
