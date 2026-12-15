package br.govtech;
import io.grpc.*;
import br.govtech.rpc.*;
final class SecurityInterceptor implements ServerInterceptor {
    private static final Metadata.Key<String> AUTH = Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    @Override public <Q,S> ServerCall.Listener<Q> interceptCall(ServerCall<Q,S> call, Metadata headers, ServerCallHandler<Q,S> next) {
        String operation=call.getMethodDescriptor().getBareMethodName();
        String origin=String.valueOf(call.getAttributes().get(Grpc.TRANSPORT_ATTR_REMOTE_ADDR));
        String[] actor={"anonymous"};
        var audited=new ForwardingServerCall.SimpleForwardingServerCall<Q,S>(call) {
            private boolean closed;
            @Override public synchronized void close(Status status, Metadata trailers) {
                if(closed) return; closed=true;
                try { Store.audit(actor[0],operation,origin,status.getCode().name()); }
                catch(Exception e) { status=Status.UNAVAILABLE.withDescription("Audit unavailable"); }
                super.close(status,trailers);
            }
        };
        Identity id=null;
        if (!"Login".equals(operation)) {
            try {
                String h=headers.get(AUTH);
                if(h==null || !h.startsWith("Bearer ")) throw new IllegalArgumentException();
                id=Identity.verify(h.substring(7)); actor[0]=id.user();
            } catch(Exception e) { audited.close(Status.UNAUTHENTICATED,new Metadata()); return new ServerCall.Listener<Q>(){}; }
        }
        final Identity principal=id;
        Context context=id==null?Context.current():Context.current().withValue(Identity.CURRENT,id);
        var listener=Contexts.interceptCall(context,audited,headers,next);
        return new ForwardingServerCallListener.SimpleForwardingServerCallListener<Q>(listener) {
            boolean denied;
            @Override public void onMessage(Q message) {
                if(message instanceof LoginRequest login) {
                    String name=login.getUsername();
                    actor[0]=Identity.USERS.containsKey(name)?name:"unknown";
                } else if(!allowed(principal,operation,message)) {
                    denied=true; audited.close(Status.PERMISSION_DENIED,new Metadata()); return;
                }
                super.onMessage(message);
            }
            @Override public void onHalfClose() { if(!denied) super.onHalfClose(); }
            @Override public void onCancel() { audited.close(Status.CANCELLED,new Metadata()); super.onCancel(); }
        };
    }
    static boolean allowed(Identity id,String op,Object message) {
        if(id==null) return false;
        if("Audit".equals(op)) return id.role().equals("AUDITOR");
        if(!(message instanceof DocumentRequest r) || r.getAgency().isBlank() || r.getOwner().isBlank()) return false;
        if(!"Consult".equals(op) && !"Issue".equals(op)) return false;
        return switch(id.role()) {
            case "ADMIN" -> true;
            case "OFFICER" -> id.agency().equals(r.getAgency());
            case "CITIZEN" -> "Consult".equals(op) && id.user().equals(r.getOwner());
            default -> false;
        };
    }
}
