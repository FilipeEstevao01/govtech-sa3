package br.govtech;
import br.govtech.rpc.*;
import io.grpc.*;
import io.grpc.stub.MetadataUtils;
import io.grpc.netty.shaded.io.grpc.netty.*;
import java.io.File;
import java.util.concurrent.TimeUnit;
public final class Client {
    static GovTechGrpc.GovTechBlockingStub login(GovTechGrpc.GovTechBlockingStub stub,String user) {
        String token=stub.login(LoginRequest.newBuilder().setUsername(user).setPassword(System.getenv("PASS_"+user.toUpperCase(java.util.Locale.ROOT))).build()).getToken();
        Metadata h=new Metadata(); h.put(Metadata.Key.of("authorization",Metadata.ASCII_STRING_MARSHALLER),"Bearer "+token);
        return stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(h));
    }
    static void expect(Status.Code code,Runnable r) {
        try { r.run(); throw new AssertionError("Expected "+code); }
        catch(StatusRuntimeException e) { if(e.getStatus().getCode()!=code) throw e; System.out.println("PASS: "+code); }
    }
    
    public static void main(String[] args) throws Exception {
        var channel=NettyChannelBuilder.forAddress("server",8443).sslContext(GrpcSslContexts.forClient().trustManager(new File("/certs/ca.crt")).build()).build();
        try {
            var base=GovTechGrpc.newBlockingStub(channel).withDeadlineAfter(60,TimeUnit.SECONDS);
            var officer=login(base,"servidor"); var citizen=login(base,"cidadao"); var admin=login(base,"admin"); var auditor=login(base,"auditor");
            var req=DocumentRequest.newBuilder().setAgency("DETRAN").setOwner("cidadao").build();
            var doc=officer.issue(req); System.out.println("PASS: issued "+doc.getId());
            var query=req.toBuilder().setId(doc.getId()).build();
            if(!citizen.consult(query).getId().equals(doc.getId())) throw new AssertionError();
            System.out.println("PASS: own document");
            expect(Status.Code.PERMISSION_DENIED,()->citizen.issue(req));
            expect(Status.Code.PERMISSION_DENIED,()->officer.issue(req.toBuilder().setAgency("SAUDE").build()));
            expect(Status.Code.PERMISSION_DENIED,()->citizen.consult(query.toBuilder().setOwner("other").build()));
            expect(Status.Code.UNAUTHENTICATED,()->base.consult(query));
            expect(Status.Code.UNAUTHENTICATED,()->base.login(LoginRequest.newBuilder().setUsername("cidadao").setPassword("wrong").build()));
            Metadata bad=new Metadata(); bad.put(Metadata.Key.of("authorization",Metadata.ASCII_STRING_MARSHALLER),"Bearer invalid");
            expect(Status.Code.UNAUTHENTICATED,()->base.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(bad)).consult(query));
            admin.issue(req.toBuilder().setAgency("SAUDE").build()); System.out.println("PASS: admin cross-agency");
            expect(Status.Code.PERMISSION_DENIED,()->officer.audit(AuditRequest.getDefaultInstance()));
            var logs=auditor.audit(AuditRequest.getDefaultInstance()); if(logs.getEntriesCount()==0) throw new AssertionError();
            System.out.println("PASS: audit access"); logs.getEntriesList().forEach(System.out::println);
        } finally { channel.shutdownNow().awaitTermination(5,TimeUnit.SECONDS); }
    }
}
