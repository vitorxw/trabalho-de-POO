# Missão de inspeção com o drone Tello

Atividade prática final de Programação Orientada a Objetos, em Java. O programa conduz um drone Tello por um retângulo informado pelo operador, valida os movimentos e grava um relatório em CSV. A mesma missão roda no modo simulado e no modo real.

Autor: Vitor Brito Carvalho

Vídeo da apresentação: pasta video, arquivo Missao-Tello-3D-voz-do-Vitor.mp4

Site para testar a missão em 3D: https://trabalho-de-poo.vercel.app

Documento completo do trabalho, com o passo a passo, o código de referência, todo o código Java e os testes: arquivo Documento completo do trabalho.pdf

## Como executar

Requer JDK 17 ou mais novo.

```
javac -encoding UTF-8 -d out src/*.java
java -cp out Testes
java -cp out Main
```

No Main, escolha o modo 1 para o simulador ou o modo 2 para o Tello real. No modo real, ligue o drone, conecte o computador à rede Wi-Fi dele e informe o lado máximo definido pelo professor. Voe só em área livre e sob supervisão, depois de validar no simulador.

## Estrutura

| Classe | Responsabilidade |
| --- | --- |
| Drone | Interface com as seis operações do drone |
| DroneSimulado | Simula posição, orientação, bateria e voo, com falha programável |
| DroneTello | Envia comandos de texto por UDP para 192.168.10.1, porta 8889 |
| AcaoDeVoo | Classe abstrata de uma ação |
| Decolar, Avancar, GirarDireita, Pousar | Ações de voo, cada uma com seu comportamento |
| Missao | Monta o retângulo, valida as medidas e executa a lista de ações |
| RelatorioMissao | Registra horário, ação, parâmetro e resultado e salva em CSV |
| FalhaDroneException, FalhaComunicacaoException | Recusa do drone e falta de resposta |
| Main | Escolhe o modo uma vez e pede confirmação antes da decolagem |
| Testes | Cenários do enunciado e teste da comunicação UDP com um Tello falso |

Encapsulamento: nenhum atributo é público, as ações validam seus parâmetros no construtor e a Missao guarda uma cópia imutável da lista de ações. Polimorfismo: Missao chama acao.executar(drone) sem if ou switch para identificar classes.

## Testes

O comando java -cp out Testes executa sete verificações: missão válida, distância inválida, bateria 29%, bateria 30%, falha no segundo avanço, missão por UDP contra um Tello falso e a ordem dos comandos do SDK. A pasta exemplos tem dois relatórios gerados no simulador.

O drone real ainda não foi testado.

## Comandos do SDK usados

command, battery?, takeoff, forward x (20 a 500 cm), cw x (1 a 360 graus) e land, conforme o Tello SDK 2.0. O Tello pousa sozinho após 15 segundos sem comandos.

## Código de referência

A comunicação UDP foi baseada no projeto jTello: GNAMINGO. jTello, arquivo JTello.java. GitHub. https://github.com/gnamingo/jTello/blob/master/JTello.java. Acesso em: dez. 2026. A página não indica licença, por isso nada foi copiado além de ideias e trechos curtos de referência.

Adaptações em DroneTello: implementa a interface Drone, confere a resposta ok, usa limite de tempo de 15 segundos, descarta respostas atrasadas e permite configurar endereço e portas para testar sem drone.

## Site Missão Tello 3D

O site https://trabalho-de-poo.vercel.app mostra na esquerda os comandos pedidos pelo professor, cada um com o código Java do trabalho e o comando para copiar. Na direita ficam o drone em 3D, o terminal de entrada, o terminal de saída e o resultado de cada execução, que diz se o teste foi aprovado.

O back end é o arquivo site/ServidorTello.java, que usa as classes da pasta src. A Vercel publica o site a cada envio para a branch main, usando o Dockerfile da raiz. Detalhes em site/LEIA-ME.md.

## Limitações

- As respostas do Tello não identificam o comando. Depois de um tempo esgotado, uma resposta atrasada pode ser confundida com a de outro comando.
- O programa não usa o comando emergency do SDK.
- O enunciado cita o SDK 1.3 e foi usado o manual 2.0.

Apoio de IA: o código, os testes, o site e a documentação foram produzidos com apoio do Claude, assistente de IA da Anthropic.
