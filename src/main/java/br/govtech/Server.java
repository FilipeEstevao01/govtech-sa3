package br.govtech;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import java.io.File;
public final class Server {
    public static void main(String[] args) throws Exception {
        Identity.algorithm();
        try(var connection=Store.connect()) { if(!connection.isValid(5)) throw new IllegalStateException("Database unavailable"); }
        var server=NettyServerBuilder.forPort(8443).useTransportSecurity(new File("/certs/server.crt"),new File("/certs/server.key"))
            .addService(new GovService()).intercept(new SecurityInterceptor()).build().start();
        Runtime.getRuntime().addShutdownHook(new Thread(server::shutdown));
        System.out.println("GovTech TLS port 8443"); server.awaitTermination();
    }
}
