package com.pokedex.app;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.json.JSONObject;

public class PokeDexFrame extends JFrame {

    private JTextField txtBusqueda;
    private JButton btnBuscar;
    private JLabel lblNombre;
    private JLabel lblImagen;

    public PokeDexFrame() {
        // Configuración de la ventana principal
        setTitle("Pokédex Java Swing + PokéAPI");
        setSize(400, 440);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // Panel superior con buscador
        JPanel panelSuperior = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 12));
        panelSuperior.setBackground(new Color(220, 38, 38));

        txtBusqueda = new JTextField("pikachu", 15);
        txtBusqueda.setFont(new Font("SansSerif", Font.PLAIN, 14));

        btnBuscar = new JButton("Buscar");
        btnBuscar.setFont(new Font("SansSerif", Font.BOLD, 13));
        btnBuscar.setCursor(new Cursor(Cursor.HAND_CURSOR));

        panelSuperior.add(txtBusqueda);
        panelSuperior.add(btnBuscar);
        add(panelSuperior, BorderLayout.NORTH);

        // Panel central para mostrar resultado
        JPanel panelCentral = new JPanel(new BorderLayout(10, 10));
        panelCentral.setBackground(Color.WHITE);
        panelCentral.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        lblNombre = new JLabel("Presiona Buscar para iniciar", SwingConstants.CENTER);
        lblNombre.setFont(new Font("SansSerif", Font.BOLD, 20));
        lblNombre.setForeground(new Color(30, 41, 59));

        lblImagen = new JLabel("Sprite del Pokémon", SwingConstants.CENTER);
        lblImagen.setForeground(Color.GRAY);

        panelCentral.add(lblNombre, BorderLayout.NORTH);
        panelCentral.add(lblImagen, BorderLayout.CENTER);
        add(panelCentral, BorderLayout.CENTER);

        // Eventos: Clic en el botón o tecla Enter en el JTextField
        btnBuscar.addActionListener(e -> buscarPokemon());
        txtBusqueda.addActionListener(e -> buscarPokemon());
    }

    private void buscarPokemon() {
        String query = txtBusqueda.getText().trim().toLowerCase();
        if (query.isEmpty()) {
            lblNombre.setText("Ingresa un nombre o número");
            return;
        }

        // Estado de carga en la interfaz
        btnBuscar.setEnabled(false);
        lblNombre.setText("Buscando...");
        lblImagen.setIcon(null);
        lblImagen.setText("Cargando sprite...");

        // SwingWorker ejecuta la red en segundo plano sin congelar el JFrame
        SwingWorker<ResultadoPokemon, Void> worker = new SwingWorker<>() {
            @Override
            protected ResultadoPokemon doInBackground() throws Exception {
                String urlApi = "https://pokeapi.co/api/v2/pokemon/" + query;

                HttpClient client = HttpClient.newBuilder()
                        .version(HttpClient.Version.HTTP_1_1)
                        .proxy(ProxySelector.getDefault())
                        .connectTimeout(Duration.ofSeconds(10))
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .build();

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(urlApi))
                        .header("User-Agent", "Java-Pokedex-App")
                        .GET()
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    throw new Exception("No se encontró el Pokémon: " + query);
                }

                // Parsear JSON
                JSONObject json = new JSONObject(response.body());
                int id = json.getInt("id");
                String nombre = "#" + id + " " + json.getString("name").toUpperCase();
                String spriteUrl = json.getJSONObject("sprites").optString("front_default", "");

                // Descargar y escalar la imagen a 180x180 px
                ImageIcon iconoEscalado = null;
                if (!spriteUrl.isEmpty()) {
                    HttpRequest imgRequest = HttpRequest.newBuilder()
                            .uri(URI.create(spriteUrl))
                            .header("User-Agent", "Java-Pokedex-App")
                            .GET()
                            .build();

                    HttpResponse<InputStream> imgResponse = client.send(imgRequest, HttpResponse.BodyHandlers.ofInputStream());
                    BufferedImage imgOriginal = ImageIO.read(imgResponse.body());
                    if (imgOriginal != null) {
                        Image imgEscalada = imgOriginal.getScaledInstance(180, 180, Image.SCALE_SMOOTH);
                        iconoEscalado = new ImageIcon(imgEscalada);
                    }
                }

                return new ResultadoPokemon(nombre, iconoEscalado);
            }

            @Override
            protected void done() {
                btnBuscar.setEnabled(true);
                try {
                    ResultadoPokemon res = get();
                    lblNombre.setText(res.nombre);
                    if (res.icono != null) {
                        lblImagen.setText("");
                        lblImagen.setIcon(res.icono);
                    } else {
                        lblImagen.setText("Sprite no disponible");
                    }
                } catch (Exception ex) {
                    lblImagen.setIcon(null);
                    // Recuperar la causa real del error
                    Throwable causa = ex.getCause();
                    if (causa != null) {
                        System.err.println("Error real: " + causa.getMessage());
                        causa.printStackTrace();
                    } else {
                        System.err.println("Error: " + ex.getMessage());
                        ex.printStackTrace();
                    }
                    String mensaje = ex.getMessage();
                    if (mensaje != null && mensaje.contains("No se encontró")) {
                        lblNombre.setText("Pokémon no encontrado");
                        lblImagen.setText("Verifica el nombre o ID");
                    } else {
                        lblNombre.setText("Error de conexión");
                        lblImagen.setText("Revisa Internet o la PokéAPI");
                    }
                }
            }
        };

        worker.execute();
    }

    // Clase auxiliar interna para transportar nombre e icono
    private static class ResultadoPokemon {
        final String nombre;
        final ImageIcon icono;

        ResultadoPokemon(String nombre, ImageIcon icono) {
            this.nombre = nombre;
            this.icono = icono;
        }
    }

    public static void main(String[] args) {
        // Usa IPv4 y detecta automáticamente el proxy configurado en Windows
        System.setProperty("java.net.preferIPv4Stack", "true");
        System.setProperty("java.net.useSystemProxies", "true");

        SwingUtilities.invokeLater(() -> {
            new PokeDexFrame().setVisible(true);
        });
    }
}