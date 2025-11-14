package proyecto2025.charruabus.Util;

import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class ConfigUtils implements EnvironmentAware {
    public static Environment env;

    @Override
    public void setEnvironment(Environment environment) {
        ConfigUtils.env = environment;
    }

    /**
     * Obtiene el valor de la clave; si NO existe en ninguna property‐source
     * (env vars, system props, application.yml, args, etc.), lanza IllegalStateException.
     */
    public static String get(String key) {
        return env.getRequiredProperty(key);
    }

    /**
     * Igual, pero convierte el valor al tipo T.
     */
    public static <T> T get(String key, Class<T> targetType) {
        return env.getRequiredProperty(key, targetType);
    }
}
