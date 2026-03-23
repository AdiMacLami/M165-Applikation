package org.example;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class MainApp extends Application {
    private DatabaseService dbService;
    private Label statusBar;

    @Override
    public void start(javafx.stage.Stage stage) {
        try {
            dbService = new DatabaseService();
        } catch (Exception e) {
            System.err.println("Datenbank konnte nicht geladen werden. App startet eingeschränkt.");
        }
        
        stage.setTitle("Professional Film Manager Pro - Final Edition");

        VBox root = new VBox();
        TabPane tabPane = new TabPane();
        tabPane.getTabs().add(createCollectionTab("actors", "Schauspieler"));
        tabPane.getTabs().add(createCollectionTab("directors", "Regisseure"));
        tabPane.getTabs().add(createCollectionTab("films", "Filme"));
        VBox.setVgrow(tabPane, Priority.ALWAYS);

        statusBar = new Label("Bereit");
        statusBar.getStyleClass().add("status-bar");
        statusBar.setMaxWidth(Double.MAX_VALUE);
        statusBar.setPadding(new Insets(5, 10, 5, 10));

        root.getChildren().addAll(tabPane, statusBar);

        Scene scene = new Scene(root, 1200, 850);
        if (getClass().getResource("/style.css") != null) {
            scene.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());
        }
        stage.setScene(scene);
        stage.show();
    }

    private Tab createCollectionTab(String collectionName, String title) {
        Tab tab = new Tab(title);
        tab.setClosable(false);

        BorderPane layout = new BorderPane();
        layout.setPadding(new Insets(20));

        ObservableList<Document> docList = FXCollections.observableArrayList();
        ListView<Document> listView = new ListView<>(docList);
        VBox formArea = new VBox(15);
        final DocumentWrapper currentDoc = new DocumentWrapper();

        // --- Unified Search UI ---
        VBox searchContainer = new VBox(10);
        searchContainer.getStyleClass().add("search-container");
        
        HBox searchBar = new HBox(10);
        searchBar.setAlignment(Pos.CENTER_LEFT);
        
        ComboBox<String> searchFieldSelector = new ComboBox<>();
        searchFieldSelector.setPrefWidth(150);
        
        TextField searchInput = new TextField();
        searchInput.setPromptText("Suchen...");
        HBox.setHgrow(searchInput, Priority.ALWAYS);

        ComboBox<String> sortSelector = new ComboBox<>();
        sortSelector.setPromptText("Sortieren nach");
        sortSelector.setPrefWidth(150);
        List<String> sortFields = new ArrayList<>();
        sortFields.add("Keine");
        if (collectionName.equals("directors") || collectionName.equals("actors")) {
            sortFields.add("jahrgang");
        } else if (collectionName.equals("films")) {
            sortFields.add("directorid");
        }
        sortSelector.setItems(FXCollections.observableArrayList(sortFields));
        sortSelector.setValue("Keine");

        Button btnSearch = new Button("\uD83D\uDD0D Suchen");
        btnSearch.getStyleClass().add("btn-primary");
        Button btnReset = new Button("↻");
        btnReset.getStyleClass().add("btn-delete");
        btnReset.setTooltip(new Tooltip("Suche zurücksetzen"));

        searchBar.getChildren().addAll(searchFieldSelector, searchInput, btnSearch, btnReset);
        searchContainer.getChildren().add(searchBar);

        Runnable refreshList = () -> {
            try {
                if (dbService == null) return;
                String query = searchInput.getText().trim();
                String selectedField = searchFieldSelector.getValue();
                String sortBy = sortSelector.getValue();
                if ("Keine".equals(sortBy)) sortBy = null;

                if (query.isEmpty() || selectedField == null) {
                    docList.setAll(dbService.getAllDocumentsSorted(collectionName, sortBy, 1));
                    updateStatus("Liste geladen.");
                } else if ("Alle Felder".equals(selectedField)) {
                    // Search documents doesn't support sorting yet
                    docList.setAll(dbService.searchDocuments(collectionName, query));
                    updateStatus(docList.size() + " Treffer gefunden.");
                } else {
                    docList.setAll(dbService.searchByAttribute(collectionName, selectedField, query));
                    updateStatus(docList.size() + " Treffer gefunden.");
                }
                
                // Update Fields for ComboBox
                List<String> keys = new ArrayList<>();
                keys.add("Alle Felder");
                keys.addAll(dbService.getAllUniqueKeys(collectionName));
                
                String current = searchFieldSelector.getValue();
                searchFieldSelector.setItems(FXCollections.observableArrayList(keys));
                if (current != null && keys.contains(current)) {
                    searchFieldSelector.setValue(current);
                } else {
                    searchFieldSelector.getSelectionModel().selectFirst();
                }
            } catch (Exception e) {
                updateStatus("Fehler: " + e.getMessage());
            }
        };

        btnSearch.setOnAction(e -> refreshList.run());
        searchInput.setOnAction(e -> btnSearch.fire());
        sortSelector.setOnAction(e -> refreshList.run());

        btnReset.setOnAction(e -> {
            searchInput.clear();
            searchFieldSelector.getSelectionModel().selectFirst();
            sortSelector.setValue("Keine");
            refreshList.run();
        });

        refreshList.run();

        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Document doc, boolean empty) {
                super.updateItem(doc, empty);
                if (empty || doc == null) {
                    setText(null);
                } else {
                    String label = doc.getString("name") != null ? doc.getString("name") :
                                   doc.getString("titel") != null ? doc.getString("titel") :
                                   doc.get("_id").toString();
                    setText(label);
                }
            }
        });

        listView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                currentDoc.setDoc(newVal);
                loadDocumentToForm(newVal, formArea);
            }
        });

        VBox leftPane = new VBox(10);
        Label listHeader = new Label("Einträge:");
        listHeader.getStyleClass().add("label-header");
        
        HBox sortBar = new HBox(10);
        sortBar.setAlignment(Pos.CENTER_LEFT);
        sortBar.setPadding(new Insets(10, 0, 0, 0));
        Label lblSort = new Label("Sortieren nach:");
        sortBar.getChildren().addAll(lblSort, sortSelector);

        VBox.setVgrow(listView, Priority.ALWAYS);
        leftPane.getChildren().addAll(listHeader, searchContainer, listView, sortBar);
        leftPane.setPrefWidth(450);
        layout.setLeft(leftPane);

        formArea.setPadding(new Insets(0, 0, 0, 30));
        ScrollPane scrollPane = new ScrollPane(formArea);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("-fx-background-color: transparent;");
        layout.setCenter(scrollPane);

        HBox buttonBar = new HBox(15);
        buttonBar.setPadding(new Insets(20, 0, 0, 0));
        buttonBar.setAlignment(Pos.CENTER_LEFT);

        Button btnNew = new Button("Neu");
        Button btnSave = new Button("Speichern");
        Button btnDelete = new Button("Löschen");

        btnSave.getStyleClass().add("btn-add");
        btnDelete.getStyleClass().add("btn-delete");

        btnNew.setOnAction(e -> {
            Document sample = dbService.getSampleDocument(collectionName);
            Document newDoc = new Document();
            if (sample != null) {
                for (String k : sample.keySet()) {
                    if (!k.equals("_id")) {
                        Object val = sample.get(k);
                        if (val instanceof Document nested) {
                            Document emptyNested = new Document();
                            nested.keySet().forEach(nk -> emptyNested.append(nk, ""));
                            newDoc.append(k, emptyNested);
                        } else {
                            newDoc.append(k, "");
                        }
                    }
                }
            } else {
                newDoc.append(collectionName.equals("films") ? "titel" : "name", "");
            }
            currentDoc.setDoc(newDoc);
            loadDocumentToForm(newDoc, formArea);
            listView.getSelectionModel().clearSelection();
        });

        btnSave.setOnAction(e -> {
            try {
                Document docToSave = getDocumentFromForm(formArea);
                if (!docToSave.isEmpty()) {
                    Object existingId = (currentDoc.getDoc() != null) ? currentDoc.getDoc().get("_id") : null;
                    
                    if (existingId != null) {
                        dbService.updateDocument(collectionName, existingId, docToSave);
                        updateStatus("Eintrag aktualisiert.");
                    } else {
                        dbService.insertDocument(collectionName, docToSave);
                        updateStatus("Eintrag neu erstellt.");
                    }
                    refreshList.run();
                } else {
                    updateStatus("Dokument ist leer - Speichern abgebrochen.");
                }
            } catch (Exception ex) {
                updateStatus("Fehler beim Speichern: " + ex.getMessage());
            }
        });

        btnDelete.setOnAction(e -> {
            if (currentDoc.getDoc() != null && currentDoc.getDoc().containsKey("_id")) {
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                alert.setTitle("Löschen bestätigen");
                alert.setHeaderText("Eintrag unwiderruflich löschen?");
                alert.setContentText("Möchten Sie dieses Dokument wirklich aus der Datenbank entfernen?");
                DialogPane dialogPane = alert.getDialogPane();
                if (getClass().getResource("/style.css") != null) {
                    dialogPane.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());
                }
                dialogPane.getStyleClass().add("dialog-pane");

                alert.showAndWait().ifPresent(response -> {
                    if (response == ButtonType.OK) {
                        dbService.deleteDocument(collectionName, currentDoc.getDoc().get("_id"));
                        refreshList.run();
                        formArea.getChildren().clear();
                        updateStatus("Eintrag gelöscht.");
                    }
                });
            }
        });

        buttonBar.getChildren().addAll(btnNew, btnSave, btnDelete);
        layout.setBottom(buttonBar);

        tab.setContent(layout);
        return tab;
    }

    private void loadDocumentToForm(Document doc, VBox formArea) {
        formArea.getChildren().clear();
        Label header = new Label(doc.get("_id") != null ? "Eintrag bearbeiten" : "Neuer Eintrag");
        header.getStyleClass().add("label-header");
        formArea.getChildren().add(header);

        for (String key : doc.keySet()) {
            if (key.equals("_id")) continue;
            Object val = doc.get(key);
            if (val instanceof Document nested) {
                addNestedDocumentRow(key, nested, formArea);
            } else {
                addFieldRow(key, String.valueOf(val), formArea);
            }
        }
        
        HBox formActionButtons = new HBox(10);
        formActionButtons.setAlignment(Pos.CENTER_RIGHT);
        formActionButtons.setPadding(new Insets(10, 0, 0, 0));
        
        Button btnAddField = new Button("+ Feld");
        btnAddField.getStyleClass().add("btn-add");
        btnAddField.setOnAction(e -> {
            int index = formArea.getChildren().indexOf(formActionButtons);
            addFieldRow("", "", formArea, index);
        });
        
        Button btnAddSubDoc = new Button("+ Sub-Dokument");
        btnAddSubDoc.getStyleClass().add("btn-add");
        btnAddSubDoc.setOnAction(e -> {
            int index = formArea.getChildren().indexOf(formActionButtons);
            addNestedDocumentRow("Neues Sub-Dokument", new Document(), formArea, index);
        });
        
        formActionButtons.getChildren().addAll(btnAddField, btnAddSubDoc);
        formArea.getChildren().add(formActionButtons);
    }

    private void addFieldRow(String key, String value, VBox container) {
        addFieldRow(key, value, container, -1);
    }

    private void addNestedDocumentRow(String key, Document nestedDoc, VBox formArea) {
        addNestedDocumentRow(key, nestedDoc, formArea, -1);
    }

    private void addNestedDocumentRow(String key, Document nestedDoc, VBox formArea, int insertionIndex) {
        VBox nestedContent = new VBox(10);
        nestedContent.setPadding(new Insets(10, 10, 10, 20));
        
        TitledPane titledPane = new TitledPane(key, nestedContent);
        titledPane.setExpanded(true);
        
        TextField titleEditor = new TextField(key);
        titleEditor.textProperty().addListener((obs, oldVal, newVal) -> titledPane.setText(newVal));
        
        for (String nk : nestedDoc.keySet()) {
            addFieldRow(nk, String.valueOf(nestedDoc.get(nk)), nestedContent);
        }
        
        HBox nestedButtons = new HBox(10);
        nestedButtons.setAlignment(Pos.CENTER_RIGHT);
        Button btnAddField = new Button("+ Feld");
        btnAddField.getStyleClass().add("btn-add");
        
        btnAddField.setOnAction(e -> {
            int index = nestedContent.getChildren().indexOf(nestedButtons);
            addFieldRow("", "", nestedContent, index);
        });

        nestedButtons.getChildren().add(btnAddField);
        nestedContent.getChildren().add(nestedButtons);

        HBox row = new HBox(10);
        row.setAlignment(Pos.TOP_LEFT);
        Button btnRemove = new Button("✕");
        btnRemove.getStyleClass().add("btn-delete");
        btnRemove.setOnAction(e -> formArea.getChildren().remove(row));
        
        VBox wrapper = new VBox(5, titleEditor, titledPane);
        HBox.setHgrow(wrapper, Priority.ALWAYS);
        
        row.getChildren().addAll(wrapper, btnRemove);
        
        if (insertionIndex >= 0) formArea.getChildren().add(insertionIndex, row);
        else formArea.getChildren().add(row);
    }

    private void addFieldRow(String key, String value, VBox container, int index) {
        HBox row = new HBox(15);
        row.setAlignment(Pos.CENTER_LEFT);
        TextField keyField = new TextField(key);
        keyField.setPromptText("Feldname");
        keyField.setPrefWidth(150);
        TextField valueField = new TextField(value);
        valueField.setPromptText("Wert");
        HBox.setHgrow(valueField, Priority.ALWAYS);
        Button btnRemove = new Button("✕");
        btnRemove.getStyleClass().add("btn-delete");
        btnRemove.setOnAction(e -> container.getChildren().remove(row));
        row.getChildren().addAll(keyField, valueField, btnRemove);
        
        if (index >= 0) container.getChildren().add(index, row);
        else container.getChildren().add(row);
    }

    private Document getDocumentFromForm(VBox container) {
        Document doc = new Document();
        for (Node node : container.getChildren()) {
            if (node instanceof HBox row) {
                if (row.getChildren().size() >= 2) {
                    Node first = row.getChildren().get(0);
                    if (first instanceof TextField keyField) {
                        TextField valueField = (TextField) row.getChildren().get(1);
                        String k = keyField.getText().trim();
                        String v = valueField.getText().trim();
                        if (!k.isEmpty()) doc.append(k, v);
                    } else if (first instanceof VBox wrapper && wrapper.getChildren().size() >= 2) {
                        TextField titleField = (TextField) wrapper.getChildren().get(0);
                        TitledPane tp = (TitledPane) wrapper.getChildren().get(1);
                        String k = titleField.getText().trim();
                        VBox content = (VBox) tp.getContent();
                        if (!k.isEmpty()) {
                            doc.append(k, getDocumentFromForm(content));
                        }
                    }
                }
            }
        }
        return doc;
    }

    private void updateStatus(String message) {
        if (statusBar != null) {
            statusBar.setText("Status: " + message);
        }
    }

    private static class DocumentWrapper {
        private Document doc;
        public Document getDoc() { return doc; }
        public void setDoc(Document doc) { this.doc = doc; }
    }

    public static void main(String[] args) {
        launch(args);
    }
}