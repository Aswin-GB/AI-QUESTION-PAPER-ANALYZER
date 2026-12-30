package com.paperiq.ui.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.function.Function;

public abstract class ApiService {
    protected final HttpClient client = HttpClient.newHttpClient();
    protected final ObjectMapper mapper = new ObjectMapper();

    protected HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + path))
                .header("Accept", "application/json");
    }

    protected String baseUrl() {
        return System.getProperty("paperiq.api.base-url", "http://localhost:8080");
    }

    protected <T> T fetchJson(String path, Function<JsonNode, T> mapperFn) throws IOException, InterruptedException {
        HttpRequest request = request(path).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new IOException("Backend request failed with HTTP " + response.statusCode() + ": " + response.body());
        }
        JsonNode node = mapper.readTree(response.body());
        return mapperFn.apply(node);
    }

    protected String fetchText(String path) throws IOException, InterruptedException {
        HttpRequest request = request(path).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new IOException("Backend request failed with HTTP " + response.statusCode() + ": " + response.body());
        }
        return response.body();
    }
}
