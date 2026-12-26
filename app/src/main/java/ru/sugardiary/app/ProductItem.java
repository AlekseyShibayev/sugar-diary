package ru.sugardiary.app;

import org.json.JSONException;
import org.json.JSONObject;

public class ProductItem {
    public String name;
    public double weight;
    public double carbsPer100;

    public ProductItem(String name, double weight, double carbsPer100) {
        this.name = name;
        this.weight = weight;
        this.carbsPer100 = carbsPer100;
    }

    public double carbs() {
        return weight * carbsPer100 / 100.0;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("name", name);
        obj.put("weight", weight);
        obj.put("carbs_per_100", carbsPer100);
        return obj;
    }

    public static ProductItem fromJson(JSONObject obj) {
        return new ProductItem(
                obj.optString("name", ""),
                obj.optDouble("weight", 0),
                obj.optDouble("carbs_per_100", 0));
    }
}
