package staport.finance.gBanque;

import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Insertion de lignes de test en SQL pour les tests d'intégration qui ne veulent pas fabriquer tout le graphe d'entités
 * d'un type d'opération : les colonnes obligatoires sans valeur par défaut sont remplies d'une valeur plausible (première
 * valeur autorisée par un éventuel CHECK d'énumération), les valeurs données priment. Clés étrangères suspendues pour
 * l'insertion — seule la banque est à insérer réellement quand un mappeur la lit.
 */
public final class SqlFixtures {

    /** Suffixe unique des valeurs texte générées (colonnes à contrainte d'unicité : numéro de compte, identifiant de paiement…). */
    private static final AtomicLong UNICITE = new AtomicLong();

    private SqlFixtures() {
    }

    /**
     * Rapprochement EN_COURS de la banque : celui qui existe déjà, sinon un nouveau au mois donné. Une banque n'a jamais
     * qu'un rapprochement en cours (le domaine le lit comme unique) ; en créer un second laisse en base un état
     * impossible qui casse les tests suivants (accueil des banques, par exemple).
     */
    public static long rapprochementEnCours(JdbcTemplate jdbc, long banqueId, String dateRapprochement) {
        List<Long> existants = jdbc.queryForList(
                "SELECT id FROM rapprochement WHERE banque_id = ? AND statut = 'EN_COURS' ORDER BY id", Long.class, banqueId);
        if (!existants.isEmpty()) {
            return existants.get(0);
        }
        return jdbc.queryForObject("INSERT INTO rapprochement (banque_id, date_rapprochement, statut, created_at, updated_at) "
                + "VALUES (?, CAST(? AS date), 'EN_COURS', now(), now()) RETURNING id", Long.class, banqueId, dateRapprochement);
    }

    public static long insererLigne(JdbcTemplate jdbc, String table, Map<String, Object> valeurs) {
        return jdbc.execute((Connection con) -> {
            try (Statement st = con.createStatement()) {
                st.execute("SET session_replication_role = replica");
                try {
                    Map<String, List<String>> enums = enumerations(st, table);
                    Map<String, String> colonnes = new LinkedHashMap<>();
                    try (ResultSet rs = st.executeQuery("SELECT column_name, data_type FROM information_schema.columns "
                            + "WHERE table_schema = 'public' AND table_name = '" + table + "' AND is_nullable = 'NO' "
                            + "AND column_default IS NULL AND is_identity = 'NO' ORDER BY ordinal_position")) {
                        while (rs.next()) {
                            colonnes.put(rs.getString(1), rs.getString(2));
                        }
                    }
                    Map<String, String> litteraux = new LinkedHashMap<>();
                    for (Map.Entry<String, Object> e : valeurs.entrySet()) {
                        litteraux.put(e.getKey(), litteral(e.getValue()));
                    }
                    for (Map.Entry<String, String> col : colonnes.entrySet()) {
                        litteraux.computeIfAbsent(col.getKey(), n -> valeurParDefaut(n, col.getValue(), enums));
                    }
                    // colonnes données mais absentes de la table (ex. banque_encaissement_id sur une table sans cette colonne)
                    litteraux.keySet().removeIf(n -> !existe(st, table, n));
                    String sql = "INSERT INTO " + table + " (" + String.join(", ", litteraux.keySet()) + ") VALUES ("
                            + String.join(", ", litteraux.values()) + ") RETURNING id";
                    try (ResultSet rs = st.executeQuery(sql)) {
                        rs.next();
                        return rs.getLong(1);
                    }
                } finally {
                    st.execute("SET session_replication_role = DEFAULT");
                }
            }
        });
    }

    private static boolean existe(Statement st, String table, String colonne) {
        try (ResultSet rs = st.executeQuery("SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' "
                + "AND table_name = '" + table + "' AND column_name = '" + colonne + "'")) {
            return rs.next();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String litteral(Object valeur) {
        return valeur instanceof Number ? valeur.toString() : "'" + valeur.toString().replace("'", "''") + "'";
    }

    private static String valeurParDefaut(String colonne, String type, Map<String, List<String>> enums) {
        if (enums.containsKey(colonne)) {
            return litteral(enums.get(colonne).get(0));
        }
        return switch (type) {
            case "bigint", "integer", "smallint" -> colonne.startsWith("banque") ? "0" : "1";
            case "numeric" -> "100.00";
            case "date" -> "CURRENT_DATE";
            case "boolean" -> "false";
            case "bytea" -> "decode('00', 'hex')";
            default -> type.startsWith("timestamp") ? "now()" : "'X" + UNICITE.incrementAndGet() + "'";
        };
    }

    /** Colonne → valeurs autorisées, lues dans les contraintes CHECK de type « colonne IN (…) ». */
    private static Map<String, List<String>> enumerations(Statement st, String table) throws java.sql.SQLException {
        Map<String, List<String>> enums = new HashMap<>();
        Pattern colonne = Pattern.compile("\\((\\w+)\\)::text = ANY");
        Pattern valeur = Pattern.compile("'([^']*)'::character varying");
        try (ResultSet rs = st.executeQuery("SELECT pg_get_constraintdef(oid) FROM pg_constraint "
                + "WHERE conrelid = 'public." + table + "'::regclass AND contype = 'c'")) {
            while (rs.next()) {
                String def = rs.getString(1);
                Matcher mc = colonne.matcher(def);
                if (!mc.find()) {
                    continue;
                }
                List<String> valeurs = new ArrayList<>();
                Matcher mv = valeur.matcher(def);
                while (mv.find()) {
                    valeurs.add(mv.group(1));
                }
                if (!valeurs.isEmpty()) {
                    enums.putIfAbsent(mc.group(1), valeurs);
                }
            }
        }
        return enums;
    }
}
