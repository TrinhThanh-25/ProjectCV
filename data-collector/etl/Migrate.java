import org.flywaydb.core.Flyway;

class Migrate {
    public static void main(String[] args) {
        Flyway.configure()
            .dataSource(System.getenv("DB_URL"), System.getenv("DB_USERNAME"), System.getenv("DB_PASSWORD"))
            .locations("filesystem:" + System.getenv("MIGRATIONS_PATH"))
            .cleanDisabled(true)
            .load().migrate();
    }
}
