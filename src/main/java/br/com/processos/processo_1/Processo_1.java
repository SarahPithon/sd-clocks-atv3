package br.com.processos.processo_1;

import br.com.models.Mensagem;
import br.com.models.Processo;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class Processo_1 {

    // Porta do processo
    private static final int PortaSocket = 50051;
    // Para salvar as portas dos outros processos
    private static final Map<Integer, String> Processos = new HashMap<Integer, String>();
    private static Scanner scanner = new Scanner(System.in);
    private static Processo processo;
    // Para salvar o Out de conexão para cada processo, que permite enviar mensagens entre os processos
    private static ConcurrentHashMap<String, ObjectOutputStream> ProcessosConectados = new ConcurrentHashMap<>();
    private static Boolean EstadoSnapshot = false;
    private static List<String> ProcessosEnviaramSnapshot = new ArrayList<>();
    private static List<Mensagem> MensagensEmTransito = new ArrayList<>();

    public static void main(String[] args) {
        processo = new Processo(UUID.randomUUID(), "Processo 1", 0);
        Processos.put(50052, "Processo 2");
        Processos.put(50053, "Processo 3");

        // Thread para abrir um canal onde pode receber mensagens dos outros processos
        new Thread(() -> {
            try (ServerSocket serverSocket = new ServerSocket(PortaSocket)) {
                while (true) {
                    Socket clienteSocket = serverSocket.accept();
                    new Thread(() -> {
                        try (ObjectInputStream in = new ObjectInputStream(clienteSocket.getInputStream())) {
                            while (true) {
                                Mensagem mensagem = (Mensagem) in.readObject();
                                int clockAtualizado = Math.max(mensagem.getClockMensagem(), processo.getClockProcesso()) + 1;
                                processo.setClockProcesso(clockAtualizado);

                                if (mensagem.getTipoMensagem().equals("dados")) {
                                    processo.getMensagens().add(mensagem);

                                    if (EstadoSnapshot && !ProcessosEnviaramSnapshot.contains(mensagem.getProcessoRemetente())) {
                                        MensagensEmTransito.add(mensagem);
                                    }

                                    System.out.println("\nMensagem Recebida: " + mensagem + "\nClock da Mensagem: " + mensagem.getClockMensagem() + "\nClock: " + processo.getClockProcesso());
                                } else if (mensagem.getTipoMensagem().equals("snapshot")) {

                                    if (!EstadoSnapshot) {
                                        EstadoSnapshot = true;

                                        if (!ProcessosEnviaramSnapshot.contains(mensagem.getProcessoRemetente())) {
                                            ProcessosEnviaramSnapshot.add(mensagem.getProcessoRemetente());
                                        }

                                        for (Map.Entry<String, ObjectOutputStream> entry : ProcessosConectados.entrySet()) {
                                            String nomeProcesso = entry.getKey();
                                            ObjectOutputStream out = entry.getValue();

                                            if (!nomeProcesso.equals(mensagem.getProcessoRemetente())) {
                                                Mensagem mensagemSnapshot = new Mensagem();
                                                mensagemSnapshot.setIdMensagem(UUID.randomUUID());
                                                mensagemSnapshot.setTipoMensagem("snapshot");
                                                mensagemSnapshot.setClockMensagem(clockAtualizado);
                                                mensagemSnapshot.setProcessoRemetente(processo.getNomeProcesso());

                                                try {
                                                    out.writeObject(mensagemSnapshot);
                                                    out.flush();
                                                    System.out.println("Reecaminhou snapshot para " + nomeProcesso);
                                                } catch (IOException e) {
                                                    System.err.println(e.getMessage());
                                                }
                                            }
                                        }
                                    } else {
                                        if (!ProcessosEnviaramSnapshot.contains(mensagem.getProcessoRemetente())) {
                                            ProcessosEnviaramSnapshot.add(mensagem.getProcessoRemetente());
                                        }
                                    }

                                    if (EstadoSnapshot && ProcessosEnviaramSnapshot.size() == ProcessosConectados.size()) {
                                        System.out.println("\nSnapshot realizado com sucesso!");
                                        System.out.println("Clock: " + processo.getClockProcesso());
                                        System.out.println("Mensagens em trânsito: ");
                                        MensagensEmTransito.forEach(msg -> System.out.println("\n" + msg.toString()));

                                        EstadoSnapshot = false;
                                        ProcessosEnviaramSnapshot.clear();
                                        MensagensEmTransito.clear();
                                    }
                                }
                            }
                        } catch (IOException | ClassNotFoundException e) {
                            throw new RuntimeException(e);
                        }
                    }).start();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();

        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Thread para tentar conexão com outros processos e salvar o Out
        new Thread(() -> {
            for (Map.Entry<Integer, String> entry : Processos.entrySet()) {
                Integer portaDestino = entry.getKey();
                String processoDestino = entry.getValue();

                new Thread(() -> {
                    while (true) {
                        try {
                            Socket socket = new Socket("localhost", portaDestino);
                            System.out.println("Conectado ao servidor: " + socket);

                            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                            ProcessosConectados.put(processoDestino, out);
                            break;
                        } catch (IOException e) {
                            System.err.println("Não foi possível conectar a " + processoDestino);
                        }
                    }
                }).start();
            }
        }).start();

        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        exibirMenu();
    }

    // Função para mostrar o menu no terminal, para interação com o sistema
    private static void exibirMenu() {
        int opcao = 0;
        while (opcao != 5) {
            System.out.println("\n--- Menu " + processo.getNomeProcesso() + " --- Clock: " + processo.getClockProcesso());
            System.out.println("1 - Evento interno");
            System.out.println("2 - Enviar mensagem para outro processo");
            System.out.println("3 - Iniciar captura de estado global");
            System.out.println("5 - Sair");
            System.out.print("Escolha uma opção: ");

            try {
                opcao = scanner.nextInt();
                scanner.nextLine();

                switch (opcao) {
                    case 1:
                        processo.setClockProcesso(processo.getClockProcesso() + 1);
                        System.out.println("Evento interno simulado. Novo Clock: " + processo.getClockProcesso());
                        break;
                    case 2:
                        enviarMensagem();
                        break;
                    case 3:
                        capturaEstadoGlobal();
                        break;
                    case 5:
                        System.out.println("Saindo de " + processo.getNomeProcesso());
                        System.exit(0);
                        break;
                    default:
                        System.out.println("Opção inválida");
                }
            } catch (InputMismatchException e) {
                System.out.println("Valor descrito inválido");
                scanner.nextLine();
            }
        }
    }

    // Função para realizar o envio de uma mensagem
    private static void enviarMensagem() {
        System.out.print("Digite o nome do processo de destino: ");
        String nomeProcessoDestino = scanner.nextLine();

        if (Objects.equals(nomeProcessoDestino, processo.getNomeProcesso())) {
            System.out.println("Não é possivel enviar mensagem para o seu processo.");
            exibirMenu();
        }

        System.out.print("Digite o conteúdo da mensagem: ");
        String conteudo = scanner.nextLine();

        processo.setClockProcesso(processo.getClockProcesso() + 1);

        Mensagem mensagem = new Mensagem();
        mensagem.setIdMensagem(UUID.randomUUID());
        mensagem.setProcessoRemetente(processo.getNomeProcesso());
        mensagem.setProcessoDestinatario(nomeProcessoDestino);
        mensagem.setDataMensagem(LocalDateTime.now());
        mensagem.setClockMensagem(processo.getClockProcesso());
        mensagem.setConteudoMensagem(conteudo);
        mensagem.setTipoMensagem("dados");

        try {
            ObjectOutputStream out = ProcessosConectados.get(nomeProcessoDestino);

            out.writeObject(mensagem);
            out.flush();
            System.out.println("Mensagem enviada.\n" + "Contéudo: \n" + mensagem);
        } catch (IOException e) {
            System.err.println("Erro ao enviar mensagem");
        }
    }

    private static void capturaEstadoGlobal() {
        int clockAtualizado = processo.getClockProcesso() + 1;
        processo.setClockProcesso(clockAtualizado);
        EstadoSnapshot = true;
        ProcessosEnviaramSnapshot.clear();
        MensagensEmTransito.clear();

        for (Map.Entry<String, ObjectOutputStream> entry : ProcessosConectados.entrySet()) {
            String nomeProcesso = entry.getKey();
            ObjectOutputStream out = entry.getValue();

            Mensagem mensagemSnapshot = new Mensagem();
            mensagemSnapshot.setIdMensagem(UUID.randomUUID());
            mensagemSnapshot.setTipoMensagem("snapshot");
            mensagemSnapshot.setClockMensagem(clockAtualizado);
            mensagemSnapshot.setProcessoRemetente(processo.getNomeProcesso());

            try {
                out.writeObject(mensagemSnapshot);
                out.flush();
                System.out.println("Encaminhou snapshot para " + nomeProcesso);
            } catch (IOException e) {
                System.err.println(e.getMessage());
            }
        }

        System.out.println("\nSnapshot realizado com sucesso!");
        System.out.println("Clock: " + processo.getClockProcesso());
        System.out.println("Mensagens em trânsito: ");
        MensagensEmTransito.forEach(msg -> System.out.println("\n" + msg.toString()));
        EstadoSnapshot = false;
    }
}
