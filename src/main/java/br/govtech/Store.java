package br.govtech;
import java.sql.*;
import java.util.*;
import br.govtech.rpc.*;
final class Store {
    static Connection connect() throws SQLException {
        return DriverManager.getConnection(System.getenv("DB_URL"), "govapp", System.getenv("DB_PASSWORD"));
    }
    static void audit(String user, String operation, String origin, String status) throws SQLException {
        try (var c = connect(); var s = c.prepareStatement("INSERT INTO audit_event(actor,operation,origin,outcome) VALUES (?,?,?,?)")) {
            s.setString(1,user); s.setString(2,operation); s.setString(3,origin); s.setString(4,status); s.executeUpdate();
        }
    }
    static DocumentReply document(DocumentRequest r, boolean issue) throws SQLException {
        try (var c = connect()) {
            if (issue) {
                String id = UUID.randomUUID().toString();
                try (var s = c.prepareStatement("INSERT INTO document VALUES (?,?,?,?)")) {
                    s.setString(1,id); s.setString(2,r.getAgency()); s.setString(3,r.getOwner()); s.setString(4,"Documento publico simulado"); s.executeUpdate();
                }
                return DocumentReply.newBuilder().setId(id).setAgency(r.getAgency()).setOwner(r.getOwner()).setDescription("Documento publico simulado").build();
            }
            try (var s = c.prepareStatement("SELECT * FROM document WHERE id=? AND agency=? AND owner=?")) {
                s.setString(1,r.getId()); s.setString(2,r.getAgency()); s.setString(3,r.getOwner());
                try (var rs=s.executeQuery()) {
                    if (!rs.next()) return null;
                    return DocumentReply.newBuilder().setId(rs.getString(1)).setAgency(rs.getString(2)).setOwner(rs.getString(3)).setDescription(rs.getString(4)).build();
                }
            }
        }
    }
    static AuditReply list() throws SQLException {
        var b=AuditReply.newBuilder();
        try(var c=connect(); var s=c.createStatement(); var rs=s.executeQuery("SELECT seq, occurred_at, actor, operation, origin, outcome, hash FROM audit_event ORDER BY seq DESC LIMIT 100")) {
            while(rs.next()) b.addEntries(rs.getLong(1)+" | "+rs.getString(2)+" | "+rs.getString(3)+" | "+rs.getString(4)+" | "+rs.getString(5)+" | "+rs.getString(6)+" | "+rs.getString(7));
        }
        return b.build();
    }
}
