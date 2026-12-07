package cl.hype.tienda;

final class CorreoInstitucional {
    static final String PATRON = "(?i)^[^@\\s]+@(duoc\\.cl|profesor\\.duoc\\.cl|gmail\\.com)$";
    static final String MENSAJE = "Usa un correo @duoc.cl, @profesor.duoc.cl o @gmail.com.";

    private CorreoInstitucional() {}
}