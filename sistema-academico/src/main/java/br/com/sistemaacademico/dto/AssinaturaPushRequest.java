package br.com.sistemaacademico.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * O que o navegador entrega ao ativar as notificações (PushSubscription.toJSON()):
 * {"endpoint": "https://...", "keys": {"p256dh": "...", "auth": "..."}}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class AssinaturaPushRequest {

    private String endpoint;
    private Chaves keys;

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Chaves {
        private String p256dh;
        private String auth;

        public String getP256dh() {
            return p256dh;
        }

        public void setP256dh(String p256dh) {
            this.p256dh = p256dh;
        }

        public String getAuth() {
            return auth;
        }

        public void setAuth(String auth) {
            this.auth = auth;
        }
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public Chaves getKeys() {
        return keys;
    }

    public void setKeys(Chaves keys) {
        this.keys = keys;
    }
}
