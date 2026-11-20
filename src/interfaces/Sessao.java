package interfaces;

import java.io.Serializable;

public record Sessao(int jogadorId, String token) implements Serializable {
    private static final long serialVersionUID = 1L;
}
