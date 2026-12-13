package xyz.daikirai.client;

import net.minecraft.client.multiplayer.ServerAddress;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.InitialDirContext;

/**
 * SRV support for server addresses ({@code _minecraft._tcp.<host>}).
 *
 * Falls back to configured and public resolvers when the JNDI DNS provider cannot find a record
 * with its default configuration.
 */
public final class ServerSrv {

    /** Answers are cached for the session; a server list repaints the same address many times. */
    private static final String[] NO_RECORD = new String[0];
    private static final ConcurrentMap<String, String[]> CACHE = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> SKIP_LOOKUP = new ThreadLocal<>();

    /** Extra resolvers tried after the configured ones. */
    private static final String[] FALLBACK_RESOLVERS = {"223.5.5.5", "8.8.8.8"};

    private ServerSrv() {
    }

    /**
     * Returns the SRV target of {@code host} as {@code {target, port}}, or {@code null} when the host has
     * no usable record.
     *
     * @param host the address the player typed, without a port
     */
    private static String[] lookup(String host) {
        String[] result = CACHE.computeIfAbsent(host.toLowerCase(Locale.ROOT), key -> {
            String[] answer = query("_minecraft._tcp." + key);
            if (answer == null) return NO_RECORD;
            System.out.println("[onyx] SRV " + key + " -> " + answer[0] + ":" + answer[1]);
            return answer;
        });
        return result == NO_RECORD ? null : result;
    }

    /** Uses Minecraft's address parser without doing network I/O on the client thread. */
    public static ServerAddress parseForConnect(String address) {
        SKIP_LOOKUP.set(Boolean.TRUE);
        try {
            return ServerAddress.fromString(address);
        } finally {
            SKIP_LOOKUP.remove();
        }
    }

    public static boolean usesSrv(String host) {
        return host != null && !host.isEmpty() && host.indexOf(':') < 0 && !host.startsWith("[")
                && !"localhost".equalsIgnoreCase(host) && !host.matches("[0-9.]+");
    }

    /** Called by the server-list pinger or the connection lookup worker. */
    public static String[] resolve(String host, int port) {
        if (SKIP_LOOKUP.get() == null && port == 25565 && usesSrv(host)) {
            String[] record = lookup(host);
            if (record != null) return record;
        }
        return new String[]{host, Integer.toString(port)};
    }

    private static String[] query(String name) {
        for (String url : resolverUrls()) {
            String[] answer = query(name, url);
            if (answer != null) {
                return answer;
            }
        }
        return null;
    }

    private static String[] query(String name, String providerUrl) {
        try {
            Hashtable<String, String> env = new Hashtable<String, String>();
            env.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
            // Keep a blocked resolver from freezing the connect screen.
            env.put("com.sun.jndi.dns.timeout.initial", "1500");
            env.put("com.sun.jndi.dns.timeout.retries", "1");
            if (providerUrl != null) {
                env.put("java.naming.provider.url", providerUrl);
            }
            InitialDirContext context = new InitialDirContext(env);
            Attributes attributes;
            try {
                attributes = context.getAttributes(name, new String[]{"SRV"});
            } finally {
                context.close();
            }
            Attribute srv = attributes == null ? null : attributes.get("SRV");
            if (srv == null || srv.size() == 0) {
                return null;
            }
            // Records look like "priority weight port target."
            String[] best = null;
            int bestPriority = Integer.MAX_VALUE;
            int bestWeight = -1;
            for (int i = 0; i < srv.size(); i++) {
                String record = String.valueOf(srv.get(i));
                String[] parts = record.trim().split("\\s+");
                if (parts.length < 4) {
                    continue;
                }
                try {
                    int priority = Integer.parseInt(parts[0]);
                    int weight = Integer.parseInt(parts[1]);
                    int port = Integer.parseInt(parts[2]);
                    String target = parts[3];
                    if (target.endsWith(".")) {
                        target = target.substring(0, target.length() - 1);
                    }
                    if (target.isEmpty() || port <= 0 || port > 65535) {
                        continue;
                    }
                    if (priority < bestPriority || priority == bestPriority && weight > bestWeight) {
                        bestPriority = priority;
                        bestWeight = weight;
                        best = new String[]{target, Integer.toString(port)};
                    }
                } catch (NumberFormatException ignored) {
                    // Malformed record: keep looking.
                }
            }
            return best;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** {@code dns:} first, then the machine's resolvers, then a couple of public ones. */
    private static List<String> resolverUrls() {
        List<String> urls = new ArrayList<String>();
        urls.add("dns:");
        for (String server : systemResolvers()) {
            urls.add("dns://" + server);
        }
        for (String server : FALLBACK_RESOLVERS) {
            urls.add("dns://" + server);
        }
        return urls;
    }

    /** The configured DNS servers, read through the JDK's own resolver configuration. */
    private static List<String> systemResolvers() {
        List<String> servers = new ArrayList<String>();
        try {
            Class<?> type = Class.forName("sun.net.dns.ResolverConfiguration");
            Method open = type.getMethod("open");
            Object configuration = open.invoke(null);
            Method nameservers = type.getMethod("nameservers");
            Object value = nameservers.invoke(configuration);
            if (value instanceof List) {
                for (Object server : (List<?>) value) {
                    servers.add(String.valueOf(server));
                }
            }
        } catch (Throwable ignored) {
            // Not available on this JVM: the fallbacks still cover it.
        }
        return servers;
    }
}
