package client;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.Scanner;

import interfaces.IJogo;

/**
 * O cliente contém o laço principal de interação com o usuário e interage com o sistema distribuído através de uma referência remota transparente
 * ClienteJogo
 */
public class ClienteJogo {
    public static void main(String[] args) {
        try {
            // Conecta ao Registry do servidor na porta 1099
            Registry registry = LocateRegistry.getRegistry("localhost", 1099);
            
            //Obtém o Stub (Proxy) do serviço remoto
            IJogo jogo = (IJogo) registry.lookup("JogoService");

            Scanner scanner = new Scanner(System.in);
            System.out.println("Digite seu nome");
            String nome = scanner.nextLine();

            int meuId = jogo.registrarJogador(nome);
            if(meuId == -1){
                System.out.println("O jogo já está cheio!");
                return;
            }

            System.out.println("Você entrou como Jogador " + meuId);

            while (true) {
                System.out.println(jogo.obterEstadoJogo());
                System.out.println("Sua jogada (posição - a 8, ou -1 para atualizar): ");
                int posicao = scanner.nextInt();

                if(posicao >= 0 && posicao <= 8){
                    boolean sucesso = jogo.realizarJogada(meuId, posicao);
                    if(!sucesso){
                        System.out.println("Jogava inválida ou ainda não é sua vez");
                    }
                    Thread.sleep(1000); //Aguarda antes de atualiza o estado
                }
            }

        } catch (Exception e) {
            System.err.println("Erro no Cliente: " + e.getMessage()); 
            e.printStackTrace();   
        }
    }
}
