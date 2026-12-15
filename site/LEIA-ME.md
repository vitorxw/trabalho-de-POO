# Site Missão Tello 3D

Site para testar a missão do trabalho com o drone em 3D. Tem front end e back end.

## Partes

- `index.html`: o front end completo em um arquivo só. Na esquerda ficam os comandos pedidos pelo professor, cada um com o código Java do trabalho e o comando para copiar. Na direita ficam a cena 3D, o terminal de entrada, o terminal de saída e o resultado de cada execução.
- `ServidorTello.java`: o back end. Usa as classes da pasta `src` (Missao, Decolar, Avancar, GirarDireita, Pousar, DroneSimulado, DroneTello, RelatorioMissao e Testes) e devolve cada missão para o site desenhar. No modo 2 a classe DroneTello conversa por UDP com um Tello falso criado dentro do servidor. O servidor nunca envia comandos para um drone de verdade.
- `codigo/`: o código do front end (engine.js, cena.js com three.js, main.js e index.template.html). O `build.mjs` junta tudo no `index.html` e pega os trechos de código Java direto da pasta `src`.
- `../Dockerfile`: monta a imagem que a Vercel publica, compilando `src` e o `ServidorTello.java`.

## Na Vercel

Cada envio para a branch main do GitHub gera uma nova publicação. A Vercel usa o Dockerfile da raiz do repositório e o site já abre com o back end Java ligado.

Para conferir o back end publicado, abra o endereço do site seguido de `/api/autoteste`. Todas as respostas devem aparecer como `true`.

## No computador

Na pasta do projeto, no PowerShell:

```
javac -encoding UTF-8 -d out src/*.java
java -cp out site/ServidorTello.java --pagina site/index.html
```

Depois abra `http://localhost:8080`. Para parar, use Ctrl+C.

## Para gerar o index.html de novo

Requer Node.js. Dentro de `site/codigo`:

```
npm install
node build.mjs
```
