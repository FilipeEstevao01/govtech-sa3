package br.govtech;
import br.govtech.rpc.*;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
final class GovService extends GovTechGrpc.GovTechImplBase {
    @Override public void login(LoginRequest r, StreamObserver<TokenReply> o) {
        Identity id=Identity.login(r.getUsername(),r.getPassword());
        if(id==null) { o.onError(Status.UNAUTHENTICATED.asRuntimeException()); return; }
        o.onNext(TokenReply.newBuilder().setToken(id.token()).build()); o.onCompleted();
    }

    @Override public void consult(DocumentRequest r, StreamObserver<DocumentReply> o) { document(r,o,false); }
    @Override public void issue(DocumentRequest r, StreamObserver<DocumentReply> o) { document(r,o,true); }
    private void document(DocumentRequest r,StreamObserver<DocumentReply> o,boolean issue) {
        try { var d=Store.document(r,issue); if(d==null) { o.onError(Status.NOT_FOUND.asRuntimeException()); return; } o.onNext(d); o.onCompleted(); }
        catch(Exception e) { o.onError(Status.INTERNAL.withDescription("Database error").asRuntimeException()); }
    }
    
    @Override public void audit(AuditRequest r,StreamObserver<AuditReply> o) {
        try { o.onNext(Store.list()); o.onCompleted(); }
        catch(Exception e) { o.onError(Status.INTERNAL.asRuntimeException()); }
    }
}
