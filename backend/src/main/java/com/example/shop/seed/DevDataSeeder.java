package com.example.shop.seed;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.catalog.Category;
import com.example.shop.catalog.CategoryRepository;
import com.example.shop.catalog.Layout;
import com.example.shop.catalog.Product;
import com.example.shop.catalog.ProductRepository;
import com.example.shop.common.config.AppProperties;
import com.example.shop.common.utils.Slugs;
import com.example.shop.user.User;
import com.example.shop.user.UserRepository;
import com.example.shop.user.UserRole;

import org.springframework.context.annotation.Profile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Fills an empty database with the dev accounts from docs/contract.md and a small demo catalog. */
@Slf4j
@Component
@Profile("!prod")
@RequiredArgsConstructor
public class DevDataSeeder implements ApplicationRunner {
    private final UserRepository users;
    private final CategoryRepository categories;
    private final ProductRepository products;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;

    private record Item(String name, long priceCents, int stock, String description, Map<String, String> attributes) {
    }

    private static Item item(String name, long priceCents, int stock, String description, String... attributes) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < attributes.length; i += 2) {
            map.put(attributes[i], attributes[i + 1]);
        }
        return new Item(name, priceCents, stock, description, map);
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        users.save(User.of("Ada", "Admin", "admin@shop.test", passwordEncoder.encode("Admin123!"), UserRole.ADMIN));
        users.save(User.of("Max", "Manager", "manager@shop.test", passwordEncoder.encode("Manager123!"), UserRole.MANAGER));
        users.save(User.of("Cara", "Customer", "customer@shop.test", passwordEncoder.encode("Customer123!"), UserRole.CUSTOMER));

        Category electronics = category("Electronics", "Headphones, speakers and the gadgets around them.", null, 0);
        seed(category("Headphones", null, electronics, 0),
                item("Aurora Noise-Cancelling Headphones", 24_900, 18,
                        "Over-ear wireless headphones with adaptive noise cancelling, 40-hour battery life and a fold-flat "
                                + "design that slips into the included hard case.",
                        "Battery", "40 h", "Connectivity", "Bluetooth 5.3", "Weight", "254 g", "Color", "Graphite"),
                item("Pulse True Wireless Earbuds", 12_900, 4,
                        "Compact earbuds with a pocketable charging case, IPX4 sweat resistance and crisp call microphones.",
                        "Battery", "8 h + 24 h case", "Water resistance", "IPX4", "Color", "Pearl"),
                item("Studio Reference Monitor Headphones", 17_900, 11,
                        "Closed-back studio headphones tuned flat for mixing, with a detachable coiled cable.",
                        "Driver", "45 mm", "Impedance", "38 Ω", "Cable", "Detachable, 3 m"));
        seed(category("Smart Home", null, electronics, 1),
                item("Lumen Smart Bulb (2-Pack)", 3_900, 42,
                        "Dimmable full-colour bulbs that work with every major voice assistant, no hub required.",
                        "Fitting", "E27", "Brightness", "1100 lm", "Pack", "2 bulbs"),
                item("Haven Indoor Camera", 7_900, 3,
                        "1080p indoor camera with night vision, two-way audio and local SD-card recording.",
                        "Resolution", "1080p", "Storage", "microSD up to 256 GB", "Field of view", "130°"),
                item("Breeze Smart Thermostat", 14_900, 9,
                        "Learns your schedule in a week and trims heating bills with geofencing and room sensors.",
                        "Display", "2.4\" colour", "Wiring", "C-wire optional", "Finish", "Brushed steel"));
        seed(category("Accessories", null, electronics, 2),
                item("Braided USB-C Cable 2 m", 1_900, 120,
                        "Nylon-braided USB-C to USB-C cable rated for 100 W charging and 10 Gbps data.",
                        "Length", "2 m", "Power", "100 W", "Data", "10 Gbps"),
                item("Fold 3-in-1 Charging Stand", 8_900, 14,
                        "Charges a phone, earbuds and watch at once, then folds flat for travel.",
                        "Output", "15 W + 5 W + 3 W", "Finish", "Aluminium"));
        seed(electronics,
                item("Echo Portable Speaker", 9_900, 23,
                        "Rugged Bluetooth speaker with 360° sound, a 20-hour battery and a lanyard that clips to any bag.",
                        "Battery", "20 h", "Water resistance", "IP67", "Color", "Sage"));

        Category home = category("Home & Kitchen", "Cookware, coffee gear and pieces that make a house a home.", null, 1);
        seed(category("Cookware", null, home, 0),
                item("Cast Iron Skillet 26 cm", 4_500, 31,
                        "Pre-seasoned cast iron skillet that goes from stovetop to oven to campfire.",
                        "Diameter", "26 cm", "Material", "Cast iron", "Oven safe", "Yes"),
                item("Tri-Ply Stainless Saucepan 2 L", 6_900, 2,
                        "Tri-ply stainless steel saucepan with a tight glass lid and stay-cool handle.",
                        "Capacity", "2 L", "Induction", "Yes", "Dishwasher safe", "Yes"),
                item("Ceramic Non-Stick Fry Pan Set", 8_900, 16,
                        "Two PFAS-free ceramic pans (20 and 28 cm) that release eggs without a drop of oil.",
                        "Sizes", "20 cm, 28 cm", "Coating", "Ceramic", "Induction", "Yes"));
        seed(category("Coffee & Tea", null, home, 1),
                item("Precision Burr Coffee Grinder", 15_900, 7,
                        "Conical steel burrs with 40 grind settings, from espresso fine to cold-brew coarse.",
                        "Burrs", "40 mm conical steel", "Settings", "40", "Hopper", "250 g"),
                item("Gooseneck Pour-Over Kettle", 7_900, 21,
                        "Temperature-controlled kettle with a slim gooseneck spout for a steady, even pour.",
                        "Capacity", "0.9 L", "Temperature", "40–100 °C", "Finish", "Matte black"),
                item("Stoneware Teapot with Infuser", 3_400, 5,
                        "Hand-glazed stoneware teapot with a removable stainless infuser for loose-leaf tea.",
                        "Capacity", "800 ml", "Material", "Stoneware", "Color", "Ocean blue"));
        seed(category("Decor", null, home, 2),
                item("Linen Throw Blanket", 5_900, 26,
                        "Stonewashed linen throw that gets softer with every wash.",
                        "Size", "130 × 170 cm", "Material", "100% linen", "Color", "Oat"),
                item("Ribbed Glass Table Lamp", 8_400, 12,
                        "Warm, diffused light through a ribbed glass shade on a solid oak base.",
                        "Height", "38 cm", "Bulb", "E14, included", "Base", "Oak"));

        Category outdoor = category("Outdoor", "Gear for weekends away, from trailhead to campsite.", null, 2);
        seed(category("Camping", null, outdoor, 0),
                item("Summit 2-Person Tent", 22_900, 8,
                        "Freestanding three-season tent that pitches in five minutes and packs to the size of a loaf.",
                        "Capacity", "2 people", "Weight", "1.9 kg", "Season", "3-season"),
                item("Down Sleeping Bag -5 °C", 18_900, 1,
                        "Ethically sourced 650-fill down bag with a draft collar and two-way zip.",
                        "Comfort rating", "-5 °C", "Fill", "650 down", "Weight", "1.1 kg"),
                item("Titanium Camp Cookset", 6_400, 19,
                        "A pot, pan and two mugs that nest together and weigh less than an apple.",
                        "Material", "Titanium", "Pieces", "4", "Weight", "180 g"));
        seed(category("Cycling", null, outdoor, 1),
                item("Commuter LED Bike Light Set", 4_900, 37,
                        "USB-rechargeable front and rear lights with daylight flash modes.",
                        "Front", "800 lm", "Rear", "100 lm", "Battery", "Up to 12 h"),
                item("Aero Road Helmet", 13_900, 10,
                        "Wind-tunnel shaped helmet with MIPS protection and magnetic buckle.",
                        "Sizes", "S / M / L", "Safety", "MIPS", "Weight", "270 g"),
                item("Waterproof Pannier 20 L", 7_400, 15,
                        "Roll-top pannier that stays dry in a downpour and clicks on and off any rack.",
                        "Volume", "20 L", "Material", "Welded TPU", "Mount", "Quick-release"));

        Category apparel = category("Apparel", "Everyday clothing built to last.", null, 3);
        seed(category("Tops", null, apparel, 0),
                item("Organic Cotton Crew Tee", 2_900, 64,
                        "Heavyweight organic cotton tee with a relaxed fit that keeps its shape.",
                        "Material", "100% organic cotton", "Fit", "Relaxed", "Sizes", "XS–XXL"),
                item("Merino Base Layer", 7_900, 22,
                        "Fine merino long-sleeve that regulates temperature and resists odour for days.",
                        "Material", "100% merino", "Weight", "200 g/m²", "Sizes", "S–XL"));
        seed(category("Outerwear", null, apparel, 1),
                item("Packable Rain Shell", 12_900, 13,
                        "Three-layer waterproof shell that packs into its own chest pocket.",
                        "Waterproofing", "20,000 mm", "Weight", "310 g", "Sizes", "S–XL"),
                item("Recycled Puffer Jacket", 16_900, 4,
                        "Warm, light puffer insulated with recycled synthetic fill that works even when damp.",
                        "Fill", "Recycled synthetic", "Weight", "520 g", "Sizes", "XS–XL"));
        seed(category("Footwear", null, apparel, 2),
                item("Trail Running Shoes", 13_400, 17,
                        "Grippy, cushioned trail shoes with a rock plate and quick-lace system.",
                        "Drop", "6 mm", "Weight", "290 g", "Sizes", "EU 38–47"),
                item("Canvas Everyday Sneakers", 6_900, 28,
                        "Classic low-top canvas sneakers on a natural rubber sole.",
                        "Upper", "Organic canvas", "Sole", "Natural rubber", "Sizes", "EU 36–46"));

        // Two products show off per-product layouts; the rest use the global one.
        setLayout("aurora-noise-cancelling-headphones", new Layout(List.of(
                block("sale", "banner", "full", Map.of("text", "Launch offer: free hard case with every pair", "tone", "accent")),
                block("gallery", "gallery", "half", Map.of("style", "carousel")),
                block("buy", "buyBox", "half", Map.of("showStock", true, "showWishlist", true)),
                block("story", "richText", "full", Map.of("title", "Designed for long flights",
                        "body", "Adaptive noise cancelling listens to the cabin 200 times a second.\nForty hours of battery means London to Sydney with charge to spare.")),
                block("specs", "specs", "half", Map.of("title", "Tech specs")),
                block("desc", "description", "half", Map.of("title", "Overview")),
                block("related", "related", "full", Map.of("title", "Pairs well with", "limit", 4)))));
        setLayout("precision-burr-coffee-grinder", new Layout(List.of(
                block("gallery", "gallery", "full", Map.of("style", "grid")),
                block("buy", "buyBox", "half", Map.of("showStock", true, "showWishlist", false)),
                block("trust", "trustBadges", "half", Map.of("items", List.of("2-year warranty", "Free burr replacement", "Ships in 24 h"))),
                block("desc", "description", "full", Map.of()),
                block("related", "related", "full", Map.of("limit", 3)))));

        log.info("Seeded 3 users, {} categories and {} products", categories.count(), products.count());
    }

    private Category category(String name, String description, Category parent, int position) {
        Category category = new Category();
        category.setName(name);
        category.setSlug(Slugs.of(null, name));
        category.setDescription(description);
        category.setParentId(parent == null ? null : parent.getId());
        category.setPosition(position);
        return categories.save(category);
    }

    private void seed(Category category, Item... items) {
        for (Item item : items) {
            Product product = new Product();
            String slug = Slugs.of(null, item.name());
            product.setName(item.name());
            product.setSlug(slug);
            product.setDescription(item.description());
            product.setPriceCents(item.priceCents());
            product.setCurrency(props.storeCurrency());
            product.setStock(item.stock());
            product.setCategoryId(category.getId());
            product.setImages(new ArrayList<>(IntStream.rangeClosed(1, 3)
                    .mapToObj(n -> "https://picsum.photos/seed/" + slug + "-" + n + "/800/800").toList()));
            product.setAttributes(item.attributes());
            products.save(product);
        }
    }

    private void setLayout(String slug, Layout layout) {
        products.findBySlug(slug).orElseThrow().setLayoutOverride(layout.validated());
    }

    private static Layout.Block block(String id, String type, String width, Map<String, Object> props) {
        return new Layout.Block(id, width, type, props);
    }
}
