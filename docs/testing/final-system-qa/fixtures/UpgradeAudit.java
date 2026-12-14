import java.sql.DriverManager;
import org.flywaydb.core.Flyway;

class UpgradeAudit {
    public static void main(String[] args) throws Exception {
        String url = "jdbc:mysql://127.0.0.1:33946/bluemoon_system_qa_upgrade";
        String user = System.getenv("DB_USERNAME");
        String password = System.getenv("DB_PASSWORD");
        var migrationDir = "filesystem:Backend/src/main/resources/db/migration";
        for (String target : new String[] {"1", "2", "3", "4"}) {
            var flyway = Flyway.configure().dataSource(url, user, password)
                .locations(migrationDir).target(target).load();
            var outcome = flyway.migrate();
            System.out.printf("target=%s migrationsExecuted=%s schema=%s%n",
                target, outcome.migrationsExecuted, outcome.schemaName);
            if (target.equals("1")) {
                try (var connection = DriverManager.getConnection(url, user, password);
                     var sql = connection.createStatement()) {
                    sql.executeUpdate("INSERT INTO apartments (apartment_number, floor, area, room_number) VALUES ('QALEGACY', 6, 80, '3')");
                }
            }
        }
        var flyway = Flyway.configure().dataSource(url, user, password).locations(migrationDir).load();
        flyway.validate();
        try (var connection = DriverManager.getConnection(url, user, password);
             var sql = connection.createStatement();
             var legacy = sql.executeQuery("SELECT apartment_number, floor, area, room_number FROM apartments WHERE apartment_number='QALEGACY'")) {
            if (!legacy.next() || legacy.getInt("floor") != 6 || legacy.getDouble("area") != 80
                || !legacy.getString("room_number").equals("3")) throw new AssertionError("Legacy apartment not preserved");
            System.out.println("Flyway validation passed and the V1 apartment survived V2, V3 and V4.");
        }
    }
}
