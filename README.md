# Missão de inspeção com o drone Tello

Trabalho final de Programação Orientada a Objetos. Autor: Vitor Brito Carvalho.

Programa em Java que monta uma missão em forma de retângulo, valida as medidas, executa o percurso com um drone simulado ou com o Tello real e grava um relatório. É um projeto Maven, que abre direto no NetBeans.

Vídeo de apresentação: [video/Video do trabalho.mp4](video/Video%20do%20trabalho.mp4)

## O que precisa

- Java JDK 8 ou mais novo. O código usa só recursos que existem desde o Java 8.
- NetBeans com suporte a Maven, que é o padrão nas versões atuais. Sem NetBeans, dá para usar os scripts da seção seguinte.

## Como abrir e rodar

### No NetBeans

1. No GitHub, clique em Code e depois em Download ZIP. Extraia o arquivo.
2. No NetBeans, abra File, depois Open Project, e escolha a pasta extraída. Ela aparece com o ícone de projeto Maven e o nome MissaoTelloPOO.
3. Clique em Run Project, o triângulo verde, ou aperte F6. Abre a janela do programa.

Na primeira vez, o NetBeans baixa pela internet os componentes do Maven. Faça isso antes de conectar o computador ao Wi-Fi do Tello, porque a rede do drone não tem internet.

Se o NetBeans perguntar a classe principal, escolha missaotello.TelaMissao. A versão de terminal roda com o botão direito em Main.java e depois Run File. Os testes rodam do mesmo jeito em Testes.java.

### Sem o NetBeans

- Windows: dois cliques em rodar-windows.bat abrem a janela. No Prompt de Comando, rodar-windows.bat terminal abre a versão de terminal e rodar-windows.bat testes roda os testes.
- Linux ou Mac: sh rodar-linux-mac.sh, com terminal ou testes no final, do mesmo jeito.

Os scripts procuram o JDK, compilam para a pasta out e executam. À mão, os comandos são estes, na pasta do projeto:

```
javac -encoding UTF-8 -source 8 -target 8 -d out src/main/java/missaotello/*.java
java -cp out missaotello.TelaMissao
java -cp out missaotello.Main
java -cp out missaotello.Testes
```

## Modo simulado e os testes do enunciado

Na janela, cada botão da seção Testes do enunciado prepara os valores e executa a missão. A faixa abaixo do mapa diz se o teste foi aprovado.

| Botão | O que acontece |
|---|---|
| Teste 1 | Bateria de 80% e retângulo de 100 por 60 cm. O drone percorre 320 cm, volta à base com a orientação inicial e pousa. |
| Teste 2 | Lado de 10 cm. O programa diz qual medida corrigir e não decola. |
| Teste 3 | Bateria de 29%. A missão é recusada e o motivo vai para o relatório. |
| Teste 4 | Bateria de 30%. A missão acontece. |
| Teste 5 | O segundo avanço fica sem resposta. O avanço não é repetido, a missão para e o drone pousa; o relatório diz se o pouso foi confirmado. |
| Teste 6 | Roda a classe Testes: os cenários acima e testes da comunicação UDP com um Tello falso no próprio computador. |
| Teste 7 | Lado maior que o máximo do modo real. A missão é recusada. |

Na versão de terminal, o programa pergunta modo, bateria, avanço sem resposta, comprimento e largura, mostra a sequência planejada e pede a confirmação antes de decolar.

## Modo Tello real

1. Carregue a bateria, porque a missão exige pelo menos 30%. Use uma área livre, com piso plano e iluminado, porque o Tello usa a câmera de baixo para se estabilizar.
2. Ligue o Tello e espere a luz amarela piscar.
3. Conecte o computador ao Wi-Fi TELLO-XXXXXX. Feche o app do Tello no celular, se estiver aberto.
4. Abra o programa e escolha o modo 2, Tello real. Informe o lado máximo permitido, o comprimento e a largura.
5. Clique em Executar missão e confirme. O programa conecta, confere a bateria, decola, faz o retângulo e pousa.

Na primeira vez, o Windows pode perguntar se o Java pode usar a rede. Marque redes privadas e públicas e clique em Permitir. A rede do Tello costuma ser tratada como pública.

Durante o voo, a faixa abaixo do mapa mostra o comando que está esperando a resposta do drone, e o log mostra cada comando, a resposta e o tempo que levou. O botão Pousar agora interrompe a missão: o drone termina o movimento em andamento e pousa. Fechar a janela no meio do voo faz o mesmo antes de fechar.

## Tempo entre um comando e outro

O Tello só responde ok depois de terminar o movimento. Se recebe um comando novo enquanto ainda se move, ele recusa. Por isso o programa nunca manda o próximo comando antes da resposta do anterior, e ainda faz uma pausa para o drone estabilizar.

| Comando | Quando o Tello responde | Espera máxima pela resposta | Pausa depois do ok |
|---|---|---|---|
| command | na hora | 5 s, até 3 tentativas | nenhuma |
| battery? | na hora | 5 s, até 2 tentativas | nenhuma |
| takeoff | depois de subir e estabilizar, cerca de 7 s | 15 s | 2 s |
| forward x | depois de chegar | 7 s mais 1 s a cada 40 cm | 2 s |
| cw x | depois de girar | 7 s mais 1 s a cada 90 graus | 2 s |
| land | depois de pousar | 15 s | nenhuma |

- A pausa pode ir de 1 a 8 s no campo Pausa após movimento da janela. O limite é 8 s porque o Tello pousa sozinho se ficar 15 s sem receber comando.
- Só command e battery? são repetidos quando não há resposta, porque não movem o drone. Um movimento sem resposta nunca é repetido: o drone pode ter executado e a confirmação ter se perdido. A missão para e o programa manda pousar.
- Uma resposta que chega atrasada é descartada, para não confirmar o comando seguinte por engano.
- Se o programa fecha com o drone possivelmente no ar, ele manda land antes de sair. De qualquer forma, o Tello pousa sozinho 15 s depois do último comando.
- Para um retângulo de 100 por 60 cm, a estimativa é de cerca de 51 s. O programa mostra a estimativa antes da confirmação, e o relatório registra quanto cada etapa levou de verdade.

Os tempos de resposta da tabela são aproximados e variam com o drone, a bateria e o ambiente. Os limites de espera têm folga sobre eles.

## Se algo der errado

| O que aparece | O que fazer |
|---|---|
| o drone não respondeu ao command em 3 tentativas | Confira se o computador está no Wi-Fi TELLO, se o drone está ligado, se o app do Tello está fechado e se a VPN está desligada. Libere o Java no Firewall do Windows: Segurança do Windows, Firewall e proteção de rede, Permitir um aplicativo pelo firewall, e marque Privada e Pública para o Java ou OpenJDK Platform binary. |
| o drone respondeu "error No valid imu" para takeoff | Coloque o drone em piso plano e iluminado e tente de novo. Se continuar, reinicie o drone ou calibre a IMU pelo app do Tello. |
| RECUSADA: bateria abaixo de 30% | Carregue a bateria. |
| Corrija a medida | Use medidas de 20 a 500 cm e até o lado máximo informado. |
| NAO CONFIRMADA: sem resposta para forward | O sinal do Wi-Fi pode ter falhado. O programa não repete o avanço e manda pousar. |
| A porta local 8889 está ocupada | É só um aviso: o programa usa outra porta e continua. |
| No NetBeans: could not create parent directories | O Windows está bloqueando a gravação na pasta, o que acontece em Documentos quando a proteção contra ransomware está ligada. Extraia o projeto em outra pasta, como Downloads. |
| No NetBeans: erro ao baixar plugins do Maven | Conecte à internet e rode uma vez antes de passar para o Wi-Fi do drone. |
| javac não é reconhecido | Instale um JDK, por exemplo o Eclipse Temurin, e não só o Java para usuários. |

## Como o código está organizado

| Classe | Responsabilidade |
|---|---|
| Drone | Interface com conectar, consultarBateria, decolar, avancar, girarDireita e pousar. |
| DroneTello | Traduz cada operação em comando do SDK, envia por UDP, interpreta a resposta e cuida do tempo entre os comandos. |
| DroneSimulado | Guarda posição, orientação, bateria e estado de voo. A bateria inicial e o avanço sem resposta são configuráveis. |
| AcaoDeVoo | Classe abstrata com executar(Drone). Decolar, Avancar, GirarDireita e Pousar implementam cada uma o seu comportamento e a sua estimativa de tempo. |
| Missao | Guarda a List de ações na ordem, valida as medidas e executa cada ação sobre o drone escolhido. |
| RelatorioMissao | Registra horário, ação, parâmetro, resultado e duração, e grava em .csv. |
| FalhaDroneException e FalhaComunicacaoException | Erro do drone e falta de resposta, tratados de formas diferentes. |
| Main | Versão de terminal. |
| TelaMissao, PainelVoo, DroneNaTela, RelatorioNaTela e EstadoVoo | Janela do NetBeans, com o mapa visto de cima e o log. |
| Testes | Cenários do enunciado e testes da comunicação com um Tello falso. |

- Encapsulamento: atributos private e final, valores validados nos construtores e listas devolvidas sem permitir alteração.
- Herança: as quatro ações herdam de AcaoDeVoo, FalhaComunicacaoException herda de FalhaDroneException e RelatorioNaTela herda de RelatorioMissao.
- Interface e polimorfismo: DroneSimulado, DroneTello e DroneNaTela implementam Drone. O drone é escolhido uma vez, no início, e a Missao chama acao.executar(drone) sem if ou switch para descobrir classes.
- Composição: a Missao tem a lista de ações, e o DroneNaTela envolve o drone escolhido para desenhar o voo.
- Coleções: List de AcaoDeVoo na missão e List de linhas no relatório.

## Relatórios

Cada execução grava um arquivo na pasta relatorios, dentro da pasta do projeto, com o nome relatorio seguido da data e da hora. As colunas são horario, acao, parametro, resultado e duracao_s, separadas por ponto e vírgula, e o arquivo abre no Excel.

A pasta relatorios-de-exemplo tem os relatórios dos cinco cenários no modo simulado e um de uma missão completa por UDP com um Tello falso que imita os tempos do drone. Esse último mostra a coluna de duração preenchida e não é de um voo real.

## Código de referência

A comunicação UDP foi baseada no projeto jTello: GNAMINGO. jTello, arquivo JTello.java. GitHub. https://github.com/gnamingo/jTello/blob/master/JTello.java. Acesso em: dez. 2026. A página não indica licença, por isso nada foi copiado além de ideias e trechos curtos de referência.

Adaptações em DroneTello: implementa a interface Drone, confere a resposta ok, usa um limite de espera para cada tipo de comando, faz uma pausa depois de cada movimento, repete só o command e o battery? quando ficam sem resposta, descarta respostas atrasadas, manda land ao fechar com o drone possivelmente no ar e permite configurar endereço e portas para testar sem drone.

Comandos e regras do drone: Tello SDK 2.0 User Guide, Ryze Tech, https://dl-cdn.ryzerobotics.com/downloads/Tello/Tello%20SDK%202.0%20User%20Guide.pdf.

Apoio de IA: o código, os testes e a documentação foram produzidos com apoio do Claude, assistente de IA da Anthropic.
