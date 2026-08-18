package com.santi.b2chat.security;

// Guarda el userId del token JWT valido durante la vida de UN request,
// para que los controllers no tengan que recibir el HttpServletRequest a
// mano. OJO: es un ThreadLocal -- @Async cambia de hilo, asi que nunca se
// lee esto dentro de un metodo @Async (ver OrderService.create()); el
// controller lo lee ANTES y lo pasa como parametro explicito.
public final class CurrentUserContext {

    private static final ThreadLocal<Long> CURRENT_USER_ID = new ThreadLocal<>();

    private CurrentUserContext() {
    }

    public static void set(Long userId) {
        CURRENT_USER_ID.set(userId);
    }

    public static Long get() {
        return CURRENT_USER_ID.get();
    }

    public static void clear() {
        CURRENT_USER_ID.remove();
    }
}
