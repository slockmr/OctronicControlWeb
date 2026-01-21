/*
 DISABLED: archivo de referencia `sistemachat/Mensajes.java` deshabilitado.
 Archivo compartido solo como referencia; desactivado para evitar compilación.
*/

package com.octronic.plataforma.ui.sistemachat;

public class Mensajes {
    public String mensaje; // texto
    public String usuario; // sender uid
    public long timestamp; // epoch millis
    public boolean visto; // si fue leído por el receptor

    // campo local, no persistente en RTDB
    public transient boolean propio = false;
    // key local del mensaje (push key) para control/orden y evitar duplicados
    public transient String key;

    public Mensajes() {
        // constructor vacío requerido por Firebase
    }

    public Mensajes(String usuario, String mensaje, long timestamp, boolean visto) {
        this.usuario = usuario;
        this.mensaje = mensaje;
        this.timestamp = timestamp;
        this.visto = visto;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public boolean isVisto() {
        return visto;
    }

    public void setVisto(boolean visto) {
        this.visto = visto;
    }

    // local flag
    public boolean isPropio(){
        return propio;
    }
    public void setPropio(boolean p){ this.propio = p; }
    public String getKey(){ return key; }
    public void setKey(String k){ this.key = k; }
}
