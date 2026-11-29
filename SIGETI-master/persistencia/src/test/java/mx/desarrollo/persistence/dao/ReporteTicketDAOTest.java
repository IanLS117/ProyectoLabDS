package mx.desarrollo.persistence.dao;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReporteTicketDAOTest {
    private static final String ADMIN = "ADMIN";
    private static final String SOPORTE = "SOPORTE";
    private static EntityManagerFactory factory;
    private static ReporteTicketDAO dao;

    @BeforeAll
    static void prepararDatos() {
        factory = Persistence.createEntityManagerFactory("persistencePU", Map.of(
                "jakarta.persistence.jdbc.url", "jdbc:h2:mem:reportes;MODE=MySQL;DB_CLOSE_DELAY=-1",
                "jakarta.persistence.jdbc.driver", "org.h2.Driver",
                "jakarta.persistence.jdbc.user", "sa",
                "jakarta.persistence.jdbc.password", "",
                "hibernate.dialect", "org.hibernate.dialect.H2Dialect",
                "hibernate.hbm2ddl.auto", "create-drop"));
        dao = new ReporteTicketDAO(factory::createEntityManager);
        try (var em = factory.createEntityManager()) {
            em.getTransaction().begin();
            for (String sql : List.of(
                    "INSERT INTO rol (id_rol, nombre_rol) VALUES (1, 'Usuario final'), (2, 'Soporte'), (3, 'Administrador')",
                    "INSERT INTO permiso (id_permiso, nombre_permiso) VALUES (1, 'administrar_tickets')",
                    "INSERT INTO rol_permiso (id_rol, id_permiso) VALUES (3, 1)",
                    """
                    INSERT INTO usuario (rfc, nombre, apellidos, correo, contrasena, id_rol)
                    VALUES ('FINAL', 'Usuario', 'Prueba', 'final@example.invalid', '-', 1),
                           ('SOPORTE', 'Soporte', 'Prueba', 'soporte@example.invalid', '-', 2),
                           ('ADMIN', 'Admin', 'Prueba', 'admin@example.invalid', '-', 3)
                    """,
                    "INSERT INTO usuario_final (rfc_usuario) VALUES ('FINAL')",
                    """
                    INSERT INTO equipo (numero_inventario, marca, modelo, area_asignada, estado_hardware, rfc_usuario_asignado)
                    VALUES ('EQ', 'Marca', 'Modelo', 'Área', 'Operativo', 'FINAL')
                    """,
                    "INSERT INTO tipo_incidencia (id_tipo_incidencia, nombre, activo) VALUES (1, 'Hardware', TRUE)",
                    """
                    INSERT INTO ticket (id_ticket, folio, rfc_usuario_final, numero_inventario, id_tipo_incidencia,
                                        descripcion_problema, estatus, prioridad, fecha_hora_creacion, rfc_tecnico)
                    VALUES (1, 'REP-1', 'FINAL', 'EQ', 1, 'Revisado', 'Terminado', 'Alta', '2026-11-29 23:50:00', 'SOPORTE'),
                           (2, 'REP-2', 'FINAL', 'EQ', 1, 'Pendiente', 'Enviado', 'Baja', '2026-11-29 20:20:00', NULL),
                           (3, 'REP-3', 'FINAL', 'EQ', 1, 'Nuevo', 'Enviado', 'Alta', '2026-11-30 00:00:00', 'SOPORTE')
                    """,
                    """
                    INSERT INTO bitacora_ticket (id_ticket, tipo_evento, valor_nuevo, fecha_hora)
                    VALUES (1, 'ESTADO', 'En atención', '2026-11-29 23:55:00'),
                           (1, 'ESTADO', 'En atención', '2026-11-29 23:56:00'),
                           (1, 'ESTADO', 'Terminado', '2026-11-30 00:10:00'),
                           (2, 'CREACION', 'En atención', '2026-11-29 20:20:00')
                    """)) {
                em.createNativeQuery(sql).executeUpdate();
            }
            em.getTransaction().commit();
        }
    }

    @AfterAll
    static void cerrar() {
        if (factory != null) {
            factory.close();
        }
    }

    @Test
    void combinaFiltrosYLeeLaPrimeraAtencionYElCierreReales() {
        var resultado = dao.consultar(ADMIN, LocalDateTime.of(2026, 11, 29, 0, 0),
                LocalDateTime.of(2026, 11, 30, 0, 0), "Terminado", "Alta", SOPORTE);
        assertEquals(1, resultado.size());
        var fila = resultado.getFirst();
        assertEquals("Hardware", fila.categoria());
        assertEquals(LocalDateTime.of(2026, 11, 29, 23, 55), fila.primeraAtencion());
        assertEquals(LocalDateTime.of(2026, 11, 30, 0, 10), fila.cierre());
        assertEquals(1, dao.consultar(ADMIN, null, LocalDateTime.of(2026, 11, 30, 0, 0),
                null, "Alta", null).size());
    }

    @Test
    void incluyeSinAsignarYNoInventaFechasDeBitacora() {
        var resultado = dao.consultar(ADMIN, null, null, null, null, null);
        assertEquals(3, resultado.size());
        var sinAsignar = resultado.get(1);
        assertNull(sinAsignar.rfcTecnico());
        assertNull(sinAsignar.primeraAtencion());
        assertNull(sinAsignar.cierre());
        assertTrue(dao.consultar(ADMIN, null, null, "En atención", null, null).isEmpty());
    }

    @Test
    void exigePermisoTantoEnConsultasComoEnExportacion() {
        assertThrows(IllegalArgumentException.class, () -> dao.verificarAcceso(SOPORTE));
        assertThrows(IllegalArgumentException.class, () -> dao.consultar(SOPORTE, null, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> dao.consultar(null, null, null, null, null, null));
        assertDoesNotThrow(() -> dao.verificarAcceso(ADMIN));
    }
}
