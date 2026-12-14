package com.ndnt.services.impl.customer;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;

class ViewingAppointmentMigrationTest {
    @Test void mysqlSchemaSupportsAppointmentsAndCascade() throws Exception { verify("MySQL", "mysql"); }
    @Test void postgresSchemaSupportsAppointmentsAndCascade() throws Exception { verify("PostgreSQL", "postgresql"); }
    void verify(String mode, String dialect) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:appointments" + java.util.UUID.randomUUID() + ";MODE=" + mode + ";DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=USER")) {
            var sql = connection.createStatement();
            sql.execute("create table \"user\"(id int primary key)");
            sql.execute("create table property(id int primary key)");
            sql.execute("create table interaction(id int primary key)");
            sql.execute("insert into \"user\" values(1),(2)");
            sql.execute("insert into property values(1)");
            sql.execute("insert into interaction values(1)");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource("db/migrations/006_viewing_appointment_" + dialect + "_forward.sql"));
            String insert = "insert into viewing_appointment(property_id,seller_id,customer_id,message_id,scheduled_at,origin,status) values(1,1,2,1,current_timestamp,'SELLER','PENDING')";
            sql.execute(insert);
            assertThrows(java.sql.SQLException.class, () -> sql.execute(insert));
            sql.execute("delete from interaction where id=1");
            var rows = sql.executeQuery("select count(*) from viewing_appointment");
            assertTrue(rows.next()); assertEquals(0, rows.getInt(1));
        }
    }
}
