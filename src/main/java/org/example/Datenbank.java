import com.mongodb.client.*;
import org.bson.Document;

public class Datenbank {
    public static void main(String[] args) {

        String uri = "mongodb://localhost:27017/";

        MongoClient client = MongoClients.create(uri);

        MongoDatabase db = client.getDatabase("FilmDatenbank");

        System.out.println("Verbunden mit Atlas!");

        // Beispiel: alle Collections anzeigen
        for (String name : db.listCollectionNames()) {
            System.out.println("Collection: " + name);
        }
    }
}