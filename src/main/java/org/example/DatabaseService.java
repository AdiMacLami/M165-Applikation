package org.example;

import com.mongodb.client.*;
import com.mongodb.client.model.Indexes;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Filters.eq;

public class DatabaseService {
    private static final String CONNECTION_STRING = "mongodb://localhost:27017/";
    private static final String DATABASE_NAME = "FilmDatenbank";

    private final MongoDatabase database;

    public DatabaseService() {
        try {
            MongoClient mongoClient = MongoClients.create(CONNECTION_STRING);
            this.database = mongoClient.getDatabase(DATABASE_NAME);
            createIndexes();
        } catch (Exception e) {
            System.err.println("Fehler beim Initialisieren der Datenbank: " + e.getMessage());
            throw new RuntimeException("Datenbank-Initialisierung fehlgeschlagen", e);
        }
    }

    private void createIndexes() {
        try {
            // Create requested indexes
            database.getCollection("directors").createIndex(Indexes.ascending("jahrgang"));
            database.getCollection("actors").createIndex(Indexes.ascending("jahrgang"));
            database.getCollection("films").createIndex(Indexes.ascending("directorid"));
            System.out.println("Indexe erfolgreich erstellt oder bereits vorhanden.");
        } catch (Exception e) {
            System.err.println("Indexe konnten nicht erstellt werden: " + e.getMessage());
        }
    }

    public List<Document> getAllDocuments(String collectionName) {
        return getAllDocumentsSorted(collectionName, null, 1);
    }

    public List<Document> getAllDocumentsSorted(String collectionName, String sortField, int direction) {
        List<Document> documents = new ArrayList<>();
        FindIterable<Document> findIterable = database.getCollection(collectionName).find();
        if (sortField != null && !sortField.isEmpty()) {
            findIterable.sort(new Document(sortField, direction));
        }
        findIterable.forEach(documents::add);
        return documents;
    }

    public void insertDocument(String collectionName, Document doc) {
        database.getCollection(collectionName).insertOne(doc);
    }

    public void updateDocument(String collectionName, Object id, Document doc) {
        database.getCollection(collectionName).replaceOne(eq("_id", id), doc);
    }

    public void deleteDocument(String collectionName, Object id) {
        database.getCollection(collectionName).deleteOne(eq("_id", id));
    }

    public List<Document> searchByAttribute(String collectionName, String field, String query) {
        List<Document> documents = new ArrayList<>();
        // Exact match or regex for strings? Let's use regex for flexibility
        Document filter = new Document(field, new Document("$regex", query).append("$options", "i"));
        database.getCollection(collectionName).find(filter).forEach(documents::add);
        return documents;
    }

    public List<Document> searchDocuments(String collectionName, String query) {
        List<Document> documents = new ArrayList<>();
        // Search across all fields using a case-insensitive regex
        // Note: For very large databases, specific field indexes would be better
        Document filter = new Document("$or", new ArrayList<Document>());
        // We get a sample to know which keys to search in, or just search in common ones
        Document sample = getSampleDocument(collectionName);
        if (sample != null) {
            for (String key : sample.keySet()) {
                if (key.equals("_id")) continue;
                ((List<Document>) filter.get("$or")).add(new Document(key, new Document("$regex", query).append("$options", "i")));
            }
        }
        
        if (((List<Document>) filter.get("$or")).isEmpty()) {
            return getAllDocuments(collectionName);
        }

        database.getCollection(collectionName).find(filter).forEach(documents::add);
        return documents;
    }

    public List<String> getAllUniqueKeys(String collectionName) {
        java.util.Set<String> keys = new java.util.TreeSet<>();
        // Scan documents to find all unique attributes across the whole collection
        database.getCollection(collectionName).find().forEach(doc -> {
            keys.addAll(doc.keySet());
        });
        keys.remove("_id");
        return new java.util.ArrayList<>(keys);
    }

    public Document getSampleDocument(String collectionName) {
        return database.getCollection(collectionName).find().first();
    }
}