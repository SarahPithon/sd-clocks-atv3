package br.com.models;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Data
public class Processo {

    private UUID idProcesso;
    private String nomeProcesso;
    private Integer clockProcesso;
    private List<Mensagem> mensagens;

    public Processo(UUID idProcesso, String nomeProcesso, Integer clockProcesso) {
        this.idProcesso = idProcesso;
        this.nomeProcesso = nomeProcesso;
        this.clockProcesso = clockProcesso;
        this.mensagens = new ArrayList<>();
    }
}
