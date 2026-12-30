package com.pulsenews.reader.data

import com.pulsenews.reader.util.Diagnostics
import org.json.JSONArray
import org.json.JSONObject

enum class FeedKind { RSS, HACKER_NEWS, LOBSTERS }

/** A publisher/feed the app knows how to read. */
data class NewsSource(
    val id: String,
    val name: String,
    val host: String,
    val category: String,
    val url: String,
    val kind: FeedKind = FeedKind.RSS,
    val weightDenominator: Int = 40,
    val maxItems: Int = 25,
    /** Days a story stays eligible for clustering; slow analysis/research feeds use longer shelves. */
    val shelfLifeDays: Int = 2,
)

object NewsSources {
    val ALL: List<NewsSource> = listOf(
        NewsSource("bbc", "BBC News", "bbc.co.uk", "world", "https://feeds.bbci.co.uk/news/world/rss.xml"),
        NewsSource("aljazeera", "Al Jazeera", "aljazeera.com", "world", "https://www.aljazeera.com/xml/rss/all.xml"),
        NewsSource("dw", "DW", "dw.com", "world", "https://rss.dw.com/rdf/rss-en-all"),
        NewsSource("guardian", "The Guardian", "theguardian.com", "world", "https://www.theguardian.com/world/rss"),
        NewsSource("npr", "NPR", "npr.org", "world", "https://feeds.npr.org/1001/rss.xml"),
        NewsSource("time", "TIME", "time.com", "world", "https://time.com/feed/", weightDenominator = 20),
        NewsSource("scmp", "SCMP", "scmp.com", "world", "https://www.scmp.com/rss/91/feed", weightDenominator = 25),
        NewsSource("globalnews", "Global News", "globalnews.ca", "world", "https://globalnews.ca/world/feed/"),
        NewsSource("france24", "France 24", "france24.com", "world", "https://www.france24.com/en/rss"),
        NewsSource("skynews", "Sky News", "news.sky.com", "world", "https://feeds.skynews.com/feeds/rss/world.xml"),
        NewsSource("cbc", "CBC News", "cbc.ca", "world", "https://www.cbc.ca/cmlink/rss-world"),
        NewsSource("abcau", "ABC Australia", "abc.net.au", "world", "https://www.abc.net.au/news/feed/51120/rss.xml"),
        NewsSource("abcnews", "ABC News", "abcnews.com", "world", "https://abcnews.com/abcnews/topstories"),
        NewsSource("elpaisenglish", "El País English", "english.elpais.com", "world", "https://feeds.elpais.com/mrss-s/pages/ep/site/english.elpais.com/portada"),
        NewsSource("japantimes", "The Japan Times", "japantimes.co.jp", "world", "https://www.japantimes.co.jp/feed/"),
        NewsSource("ie", "Indian Express", "indianexpress.com", "india", "https://indianexpress.com/section/india/feed/"),
        NewsSource("hindu", "The Hindu", "thehindu.com", "india", "https://www.thehindu.com/news/national/feeder/default.rss"),
        NewsSource("ndtv", "NDTV", "ndtv.com", "india", "https://feeds.feedburner.com/ndtvnews-top-stories"),
        NewsSource("toi", "Times of India", "timesofindia.indiatimes.com", "india", "https://timesofindia.indiatimes.com/rssfeedstopstories.cms"),
        NewsSource("thoughtfulindia", "Thoughtful India", "thoughtfulindia.com", "india", "https://thoughtfulindia.com/feed.xml", weightDenominator = 30),
        NewsSource("ht", "Hindustan Times", "hindustantimes.com", "india", "https://www.hindustantimes.com/feeds/rss/india-news/rssfeed.xml"),
        NewsSource("news18", "News18", "news18.com", "india", "https://www.news18.com/rss/india.xml"),
        NewsSource("thefederal", "The Federal", "thefederal.com", "india", "https://thefederal.com/feed"),
        NewsSource("db", "Divya Bhaskar", "divyabhaskar.co.in", "gujarat", "https://divyabhaskar.co.in/rss-v1--category-1035.xml"),
        NewsSource("sandesh", "Sandesh", "sandesh.com", "gujarat", "https://sandesh.com/rss/gujarat.xml", weightDenominator = 20),
        NewsSource("webdunia", "Webdunia Gujarati", "gujarati.webdunia.com", "gujarat", "https://gujarati.webdunia.com/rss/gujarat-news.xml", weightDenominator = 30),
        NewsSource("tv9gujarati", "TV9 Gujarati", "tv9gujarati.com", "gujarat", "https://tv9gujarati.com/feed", weightDenominator = 30),
        NewsSource("hn", "Hacker News", "news.ycombinator.com", "tech", "https://hn.algolia.com/api/v1/search_by_date?tags=story&hitsPerPage=60", FeedKind.HACKER_NEWS, weightDenominator = 60, maxItems = 60),
        NewsSource("lobsters", "Lobsters", "lobste.rs", "tech", "https://lobste.rs/hottest.json", FeedKind.LOBSTERS, weightDenominator = 25, maxItems = 25),
        NewsSource("ars", "Ars Technica", "arstechnica.com", "tech", "https://feeds.arstechnica.com/arstechnica/index"),
        NewsSource("wired", "Wired", "wired.com", "tech", "https://www.wired.com/feed/rss"),
        NewsSource("verge", "The Verge", "theverge.com", "tech", "https://www.theverge.com/rss/index.xml"),
        NewsSource("engadget", "Engadget", "engadget.com", "tech", "https://www.engadget.com/rss.xml"),
        NewsSource("androidauthority", "Android Authority", "androidauthority.com", "tech", "https://www.androidauthority.com/feed/", weightDenominator = 30),
        NewsSource("bbcbiz", "BBC Business", "bbc.co.uk", "business", "https://feeds.bbci.co.uk/news/business/rss.xml"),
        NewsSource("cnbc", "CNBC", "cnbc.com", "business", "https://www.cnbc.com/id/100003114/device/rss/rss.html", weightDenominator = 30),
        NewsSource("startuppedia", "StartupPedia", "startuppedia.in", "business", "https://startuppedia.in/rss", weightDenominator = 25),
        NewsSource("mint", "Mint", "livemint.com", "business", "https://www.livemint.com/rss/news"),
        NewsSource("bs", "Business Standard", "business-standard.com", "business", "https://www.business-standard.com/rss/home_page_top_stories.rss"),
        NewsSource("businessline", "BusinessLine", "thehindubusinessline.com", "business", "https://www.thehindubusinessline.com/feeder/default.rss", weightDenominator = 30),
        NewsSource("ft", "Financial Times", "ft.com", "business", "https://www.ft.com/rss/home", weightDenominator = 30),
        NewsSource("guardianbiz", "Guardian Business", "theguardian.com", "business", "https://www.theguardian.com/uk/business/rss", weightDenominator = 30),
        NewsSource("bloomberg", "Bloomberg", "bloomberg.com", "business", "https://feeds.bloomberg.com/markets/news.rss", weightDenominator = 35),
        NewsSource("marketwatch", "MarketWatch", "marketwatch.com", "business", "https://feeds.marketwatch.com/marketwatch/topstories/", weightDenominator = 30),
        NewsSource("forbesbiz", "Forbes Business", "forbes.com", "business", "https://www.forbes.com/business/feed/"),
        NewsSource("fortune", "Fortune", "fortune.com", "business", "https://fortune.com/feed/fortune-feeds/?id=3230629"),
        NewsSource("scidaily", "ScienceDaily", "sciencedaily.com", "science", "https://www.sciencedaily.com/rss/all.xml", weightDenominator = 30),
        NewsSource("nature", "Nature", "nature.com", "science", "https://www.nature.com/nature.rss", weightDenominator = 25, maxItems = 5),
        NewsSource("nasa", "NASA", "nasa.gov", "science", "https://www.nasa.gov/rss/dyn/breaking_news.rss", weightDenominator = 25),
        NewsSource("physorg", "Phys.org", "phys.org", "science", "https://phys.org/rss-feed/", weightDenominator = 30),
        NewsSource("sciencenews", "Science News", "sciencenews.org", "science", "https://www.sciencenews.org/feed"),
        NewsSource("mitnews", "MIT News", "news.mit.edu", "science", "https://news.mit.edu/rss/feed"),

        // AI and computer science (validated direct feeds).
        NewsSource("openai", "OpenAI", "openai.com", "ai", "https://openai.com/news/rss.xml"),
        NewsSource("etai", "ET AI", "economictimes.indiatimes.com", "ai", "https://economictimes.indiatimes.com/rssfeeds/110870909.cms"),
        NewsSource("mitai", "MIT Tech Review AI", "technologyreview.com", "ai", "https://www.technologyreview.com/topic/artificial-intelligence/feed/"),
        NewsSource("deepmind", "Google DeepMind", "deepmind.google", "ai", "https://deepmind.google/blog/rss.xml"),
        NewsSource("googleresearch", "Google Research", "research.google", "ai", "https://research.google/blog/rss/"),
        NewsSource("huggingface", "Hugging Face", "huggingface.co", "ai", "https://huggingface.co/blog/feed.xml"),
        NewsSource("marktechpost", "MarkTechPost", "marktechpost.com", "ai", "https://www.marktechpost.com/feed/"),
        NewsSource("thedecoder", "The Decoder", "the-decoder.com", "ai", "https://the-decoder.com/feed/"),
        NewsSource("ieeecomputing", "IEEE Computing", "spectrum.ieee.org", "ai", "https://spectrum.ieee.org/feeds/topic/computing.rss"),
        NewsSource("scidailycs", "ScienceDaily CS", "sciencedaily.com", "ai", "https://www.sciencedaily.com/rss/computers_math/computer_science.xml"),
        NewsSource("googleai", "Google AI Blog", "blog.google", "ai", "https://blog.google/innovation-and-ai/technology/ai/rss/"),

        // Indian and global economy.
        NewsSource("eteconomy", "ET Economy", "economictimes.indiatimes.com", "economy", "https://economictimes.indiatimes.com/rssfeeds/1373380680.cms"),
        NewsSource("minteconomy", "Mint Economy", "livemint.com", "economy", "https://www.livemint.com/rss/economy"),
        NewsSource("hindueconomy", "The Hindu Economy", "thehindu.com", "economy", "https://www.thehindu.com/business/economy/feeder/default.rss"),
        NewsSource("bseconomy", "Business Standard Economy", "business-standard.com", "economy", "https://www.business-standard.com/rss/economy-102.rss"),

        // Environment and climate.
        NewsSource("mongabayindia", "Mongabay India", "india.mongabay.com", "environment", "https://india.mongabay.com/feed/"),
        NewsSource("carbonbrief", "Carbon Brief", "carbonbrief.org", "environment", "https://www.carbonbrief.org/feed/"),
        NewsSource("hinduenvironment", "The Hindu Environment", "thehindu.com", "environment", "https://www.thehindu.com/sci-tech/energy-and-environment/feeder/default.rss"),
        NewsSource("guardianenvironment", "Guardian Environment", "theguardian.com", "environment", "https://www.theguardian.com/uk/environment/rss"),
        NewsSource("mongabay", "Mongabay", "news.mongabay.com", "environment", "https://news.mongabay.com/feed/"),
        NewsSource("yaleclimate", "Yale Climate Connections", "yaleclimateconnections.org", "environment", "https://yaleclimateconnections.org/feed/"),

        // Indian auto and electric vehicles.
        NewsSource("etauto", "ET Auto", "economictimes.indiatimes.com", "auto", "https://economictimes.indiatimes.com/rssfeeds/13359412.cms"),
        NewsSource("rushlane", "RushLane", "rushlane.com", "auto", "https://www.rushlane.com/feed/"),
        NewsSource("motorbeam", "MotorBeam", "motorbeam.com", "auto", "https://www.motorbeam.com/feed/"),
        NewsSource("gaadiwaadi", "GaadiWaadi", "gaadiwaadi.com", "auto", "https://gaadiwaadi.com/feed/"),
        NewsSource("autoevindia", "Auto EV India", "autoevindia.com", "auto", "https://autoevindia.com/feed/"),
        NewsSource("indiatvauto", "India TV Auto", "indiatvnews.com", "auto", "https://indiatvnews.com/rssnews/topstory-auto.xml"),
        NewsSource("evreporter", "EVreporter", "evreporter.com", "auto", "https://evreporter.com/feed/"),
        NewsSource("electrek", "Electrek", "electrek.co", "auto", "https://electrek.co/feed/"),
        NewsSource("evtechnews", "EV Tech News", "evtechnews.in", "auto", "https://evtechnews.in/feed/"),

        // Indian personal finance and wealth.
        NewsSource("etwealth", "ET Wealth", "economictimes.indiatimes.com", "finance", "https://economictimes.indiatimes.com/rssfeeds/837555174.cms"),
        NewsSource("etinvest", "ET Invest", "economictimes.indiatimes.com", "finance", "https://economictimes.indiatimes.com/rssfeeds/48997553.cms"),
        NewsSource("mintmoney", "Mint Money", "livemint.com", "finance", "https://www.livemint.com/rss/money"),
        NewsSource("valueresearch", "Value Research", "valueresearchonline.com", "finance", "https://www.valueresearchonline.com/rss/"),
        NewsSource("freefincal", "freefincal", "freefincal.com", "finance", "https://freefincal.com/feed/"),
        NewsSource("jagoinvestor", "JagoInvestor", "jagoinvestor.com", "finance", "https://www.jagoinvestor.com/feed/"),
        NewsSource("basunivesh", "BasuNivesh", "basunivesh.com", "finance", "https://www.basunivesh.com/feed/"),
        NewsSource("stableinvestor", "Stable Investor", "stableinvestor.com", "finance", "https://stableinvestor.com/feed"),
        NewsSource("finshots", "Finshots", "finshots.in", "finance", "https://finshots.in/archive/rss/"),
        NewsSource("kuvera", "Kuvera", "kuvera.in", "finance", "https://kuvera.in/blog/feed/"),
        NewsSource("myinvestmentideas", "My Investment Ideas", "myinvestmentideas.com", "finance", "https://myinvestmentideas.com/feed"),
        NewsSource("jhunjhunwala", "Jhunjhunwala Fan Site", "rakesh-jhunjhunwala.in", "finance", "https://rakesh-jhunjhunwala.in/feed/"),
        NewsSource("safalniveshak", "Safal Niveshak", "safalniveshak.com", "finance", "https://www.safalniveshak.com/feed/"),
        NewsSource("marcellus", "Marcellus", "marcellus.in", "finance", "https://marcellus.in/blogs/feed/"),
        NewsSource("fundsindia", "FundsIndia", "fundsindia.com", "finance", "https://fundsindia.substack.com/feed"),
        NewsSource("personalfinanceplan", "Personal Finance Plan", "personalfinanceplan.in", "finance", "https://personalfinanceplan.in/feed"),

        // Health and medicine.
        NewsSource("bbchealth", "BBC Health", "bbc.co.uk", "health", "https://feeds.bbci.co.uk/news/health/rss.xml"),
        NewsSource("hinduhealth", "The Hindu Health", "thehindu.com", "health", "https://www.thehindu.com/sci-tech/health/feeder/default.rss"),
        NewsSource("nprhealth", "NPR Health", "npr.org", "health", "https://feeds.npr.org/1128/rss.xml"),
        NewsSource("scidailyhealth", "ScienceDaily Health", "sciencedaily.com", "health", "https://www.sciencedaily.com/rss/top/health.xml"),
        NewsSource("medicalxpress", "Medical Xpress", "medicalxpress.com", "health", "https://medicalxpress.com/rss-feed/"),
        NewsSource("guardianhealth", "Guardian Health", "theguardian.com", "health", "https://www.theguardian.com/society/health/rss"),
        NewsSource("iehealth", "Indian Express Health", "indianexpress.com", "health", "https://indianexpress.com/section/lifestyle/health/feed/"),
        NewsSource("statnews", "STAT News", "statnews.com", "health", "https://www.statnews.com/feed/"),

        // Additional directory feeds. These are available in Sources but opt-in to keep refreshes light.
        NewsSource("bbctop", "BBC Top Stories", "bbc.co.uk", "world", "https://feeds.bbci.co.uk/news/rss.xml"),
        NewsSource("nytworld", "NYT World", "nytimes.com", "world", "https://rss.nytimes.com/services/xml/rss/nyt/World.xml"),
        NewsSource("nythome", "NYT Home", "nytimes.com", "world", "https://rss.nytimes.com/services/xml/rss/nyt/HomePage.xml"),
        NewsSource("hinduhome", "The Hindu Home", "thehindu.com", "india", "https://www.thehindu.com/feeder/default.rss"),
        NewsSource("iefront", "Indian Express Front Page", "indianexpress.com", "india", "https://indianexpress.com/feed/"),
        NewsSource("indiatodayindia", "India Today India", "indiatoday.in", "india", "https://www.indiatoday.in/rss/1206578"),
        NewsSource("indiatodaylatest", "India Today Latest", "indiatoday.in", "india", "https://www.indiatoday.in/rss/home"),
        NewsSource("theprintindia", "ThePrint India", "theprint.in", "india", "https://theprint.in/category/india/feed/"),
        NewsSource("cnbcinvesting", "CNBC Investing", "cnbc.com", "business", "https://www.cnbc.com/id/15839069/device/rss/rss.html"),
        NewsSource("cnbcfinance", "CNBC Finance", "cnbc.com", "business", "https://www.cnbc.com/id/10000664/device/rss/rss.html"),
        NewsSource("nytbusiness", "NYT Business", "nytimes.com", "business", "https://rss.nytimes.com/services/xml/rss/nyt/Business.xml"),
        NewsSource("fastcompany", "Fast Company", "fastcompany.com", "business", "https://www.fastcompany.com/latest/rss?truncated=true"),
        NewsSource("ettop", "ET Top Stories", "economictimes.indiatimes.com", "business", "https://economictimes.indiatimes.com/rssfeedsdefault.cms"),
        NewsSource("mintmarkets", "Mint Markets", "livemint.com", "business", "https://www.livemint.com/rss/markets"),
        NewsSource("techcrunch", "TechCrunch", "techcrunch.com", "tech", "https://techcrunch.com/feed/"),
        NewsSource("techcrunchai", "TechCrunch AI", "techcrunch.com", "ai", "https://techcrunch.com/category/artificial-intelligence/feed/"),
        NewsSource("arsai", "Ars Technica AI", "arstechnica.com", "ai", "https://arstechnica.com/ai/feed/"),
        NewsSource("mittechreview", "MIT Technology Review", "technologyreview.com", "tech", "https://www.technologyreview.com/feed/"),
        NewsSource("siliconangle", "SiliconANGLE", "siliconangle.com", "tech", "https://siliconangle.com/feed/"),
        NewsSource("infoworld", "InfoWorld", "infoworld.com", "tech", "https://www.infoworld.com/feed/"),
        NewsSource("computerworld", "Computerworld", "computerworld.com", "tech", "https://www.computerworld.com/feed/"),
        NewsSource("ninetofivemac", "9to5Mac", "9to5mac.com", "tech", "https://9to5mac.com/feed/"),
        NewsSource("nasaimages", "NASA Image of the Day", "nasa.gov", "science", "https://www.nasa.gov/rss/dyn/lg_image_of_the_day.rss"),
        NewsSource("spacecom", "Space.com", "space.com", "science", "https://www.space.com/feeds.xml"),
        NewsSource("scientificamerican", "Scientific American", "scientificamerican.com", "science", "https://www.scientificamerican.com/platform/syndication/rss/"),
        NewsSource("livescience", "Live Science", "livescience.com", "science", "https://www.livescience.com/feeds.xml"),
        NewsSource("quanta", "Quanta Magazine", "quantamagazine.org", "science", "https://www.quantamagazine.org/feed/"),
        NewsSource("physorgearth", "Phys.org Earth", "phys.org", "environment", "https://phys.org/rss-feed/breaking/earth-news/earth-sciences/"),
        NewsSource("bbcscience", "BBC Science & Environment", "bbc.co.uk", "science", "https://feeds.bbci.co.uk/news/science_and_environment/rss.xml"),
        NewsSource("smithsonian", "Smithsonian", "smithsonianmag.com", "science", "https://www.smithsonianmag.com/rss/latest_articles/"),
        NewsSource("variety", "Variety", "variety.com", "entertainment", "https://variety.com/feed/"),
        NewsSource("hollywoodreporter", "Hollywood Reporter", "hollywoodreporter.com", "entertainment", "https://www.hollywoodreporter.com/feed/"),
        NewsSource("deadline", "Deadline", "deadline.com", "entertainment", "https://deadline.com/feed/"),
        NewsSource("indiewire", "IndieWire", "indiewire.com", "entertainment", "https://www.indiewire.com/feed/"),
        NewsSource("rollingstone", "Rolling Stone", "rollingstone.com", "entertainment", "https://www.rollingstone.com/feed/"),
        NewsSource("billboard", "Billboard", "billboard.com", "entertainment", "https://www.billboard.com/feed/"),
        NewsSource("pitchfork", "Pitchfork", "pitchfork.com", "entertainment", "https://pitchfork.com/feed/feed-news/rss"),
        NewsSource("nme", "NME", "nme.com", "entertainment", "https://www.nme.com/feed"),
        NewsSource("collider", "Collider", "collider.com", "entertainment", "https://collider.com/feed/"),
        NewsSource("avclub", "The A.V. Club", "avclub.com", "entertainment", "https://www.avclub.com/rss.xml"),
        NewsSource("bbcentertainment", "BBC Entertainment & Arts", "bbc.co.uk", "entertainment", "https://feeds.bbci.co.uk/news/entertainment_and_arts/rss.xml"),
        NewsSource("dezeen", "Dezeen", "dezeen.com", "design", "https://www.dezeen.com/feed/"),
        NewsSource("dezeenarchitecture", "Dezeen Architecture", "dezeen.com", "design", "https://www.dezeen.com/architecture/feed/"),
        NewsSource("archdaily", "ArchDaily", "archdaily.com", "design", "https://feeds.feedburner.com/Archdaily"),
        NewsSource("colossal", "Colossal", "thisiscolossal.com", "design", "https://www.thisiscolossal.com/feed/"),
        NewsSource("petapixel", "PetaPixel", "petapixel.com", "design", "https://petapixel.com/feed/"),
        NewsSource("fstoppers", "Fstoppers", "fstoppers.com", "design", "https://fstoppers.com/rss.xml"),
        NewsSource("yankodesign", "Yanko Design", "yankodesign.com", "design", "https://feeds.feedburner.com/yankodesign"),
        NewsSource("designboom", "Designboom", "designboom.com", "design", "https://www.designboom.com/feed/"),
        NewsSource("creativebloq", "Creative Bloq", "creativebloq.com", "design", "https://www.creativebloq.com/feeds.xml"),
        NewsSource("creativeboom", "Creative Boom", "creativeboom.com", "design", "https://www.creativeboom.com/feed/"),
        NewsSource("designmilk", "Design Milk", "design-milk.com", "design", "https://design-milk.com/feed/"),
        NewsSource("wallpaper", "Wallpaper*", "wallpaper.com", "design", "https://www.wallpaper.com/feeds.xml"),
        NewsSource("bonappetit", "Bon Appétit", "bonappetit.com", "lifestyle", "https://www.bonappetit.com/feed/rss"),
        NewsSource("minimalistbaker", "Minimalist Baker", "minimalistbaker.com", "lifestyle", "https://minimalistbaker.com/feed/"),
        NewsSource("smittenkitchen", "Smitten Kitchen", "smittenkitchen.com", "lifestyle", "https://feeds.feedburner.com/smittenkitchen"),
        NewsSource("vegrecipesindia", "Veg Recipes of India", "vegrecipesofindia.com", "lifestyle", "https://www.vegrecipesofindia.com/feed/"),
        NewsSource("atlasobscura", "Atlas Obscura", "atlasobscura.com", "lifestyle", "https://www.atlasobscura.com/feeds/latest"),
        NewsSource("lifehacker", "Lifehacker", "lifehacker.com", "lifestyle", "https://lifehacker.com/feed/rss"),
        NewsSource("htlifestyle", "HT Lifestyle", "hindustantimes.com", "lifestyle", "https://www.hindustantimes.com/feeds/rss/lifestyle/rssfeed.xml"),
        NewsSource("ielifestyle", "Indian Express Lifestyle", "indianexpress.com", "lifestyle", "https://indianexpress.com/section/lifestyle/feed/"),
        NewsSource("apartmenttherapy", "Apartment Therapy", "apartmenttherapy.com", "lifestyle", "https://www.apartmenttherapy.com/main.rss"),
        NewsSource("nomadicmatt", "Nomadic Matt", "nomadicmatt.com", "lifestyle", "https://www.nomadicmatt.com/travel-blog/feed/"),
        NewsSource("101cookbooks", "101 Cookbooks", "101cookbooks.com", "lifestyle", "https://www.101cookbooks.com/feed"),
        NewsSource("justonecookbook", "Just One Cookbook", "justonecookbook.com", "lifestyle", "https://www.justonecookbook.com/feed/"),
        NewsSource("thewoksoflife", "The Woks of Life", "thewoksoflife.com", "lifestyle", "https://thewoksoflife.com/feed/"),
        NewsSource("eater", "Eater", "eater.com", "lifestyle", "https://www.eater.com/rss/index.xml"),
        // Opt-in longform, research and data sources (world)
        NewsSource("owid", "Our World in Data", "ourworldindata.org", "world", "https://ourworldindata.org/feed", weightDenominator = 12, maxItems = 10, shelfLifeDays = 30),
        NewsSource("propublica", "ProPublica", "propublica.org", "world", "https://feeds.propublica.org/propublica/main", weightDenominator = 16, maxItems = 15, shelfLifeDays = 7),
        NewsSource("icij", "ICIJ Investigations", "icij.org", "world", "https://www.icij.org/feed/", weightDenominator = 10, maxItems = 10, shelfLifeDays = 21),
        NewsSource("bellingcat", "Bellingcat", "bellingcat.com", "world", "https://www.bellingcat.com/feed/", weightDenominator = 8, maxItems = 8, shelfLifeDays = 30),
        NewsSource("guardianlongread", "Guardian Long Read", "theguardian.com", "world", "https://www.theguardian.com/news/series/the-long-read/rss", weightDenominator = 10, maxItems = 10, shelfLifeDays = 14),
        NewsSource("pudding", "The Pudding", "pudding.cool", "world", "https://pudding.cool/rss.xml", weightDenominator = 6, maxItems = 6, shelfLifeDays = 60),
        NewsSource("noema", "Noema Magazine", "noemamag.com", "world", "https://www.noemamag.com/feed/", weightDenominator = 8, maxItems = 8, shelfLifeDays = 30),
        NewsSource("convglobal", "The Conversation Global", "theconversation.com", "world", "https://theconversation.com/global/articles.atom", weightDenominator = 12, maxItems = 12, shelfLifeDays = 7),
        // Opt-in longform, research and data sources (india)
        NewsSource("dataforindia", "Data For India", "dataforindia.com", "india", "https://dataforindia.com/rss/", weightDenominator = 8, maxItems = 10, shelfLifeDays = 14),
        NewsSource("frontline", "Frontline Magazine", "frontline.thehindu.com", "india", "https://frontline.thehindu.com/feeder/default.rss", weightDenominator = 12, maxItems = 12, shelfLifeDays = 3),
        // Opt-in longform, research and data sources (gujarat)
        NewsSource("sandeshopinion", "Sandesh Opinion", "sandesh.com", "gujarat", "https://sandesh.com/rss/opinion.xml", weightDenominator = 10, maxItems = 12, shelfLifeDays = 4),
        NewsSource("dboriginal", "Divya Bhaskar Original", "divyabhaskar.co.in", "gujarat", "https://divyabhaskar.co.in/rss-v1--category-11879.xml", weightDenominator = 10, maxItems = 12, shelfLifeDays = 5),
        // Opt-in longform, research and data sources (tech)
        NewsSource("restofworld", "Rest of World", "restofworld.org", "tech", "https://restofworld.org/feed/latest", weightDenominator = 12, maxItems = 10, shelfLifeDays = 5),
        NewsSource("themarkup", "The Markup", "themarkup.org", "tech", "https://themarkup.org/feeds/rss.xml", weightDenominator = 8, maxItems = 8, shelfLifeDays = 30),
        NewsSource("krebs", "Krebs on Security", "krebsonsecurity.com", "tech", "https://krebsonsecurity.com/feed/", weightDenominator = 10, maxItems = 10, shelfLifeDays = 10),
        NewsSource("eff", "EFF Deeplinks", "eff.org", "tech", "https://www.eff.org/rss/updates.xml", weightDenominator = 10, maxItems = 10, shelfLifeDays = 7),
        NewsSource("convtech", "The Conversation Tech", "theconversation.com", "tech", "https://theconversation.com/global/technology/articles.atom", weightDenominator = 10, maxItems = 12, shelfLifeDays = 7),
        // Opt-in longform, research and data sources (ai)
        NewsSource("epochai", "Epoch AI", "epoch.ai", "ai", "https://epoch.ai/atom.xml", weightDenominator = 8, maxItems = 10, shelfLifeDays = 30),
        NewsSource("bair", "Berkeley AI Research Blog", "bair.berkeley.edu", "ai", "https://bair.berkeley.edu/blog/feed.xml", weightDenominator = 8, maxItems = 10, shelfLifeDays = 30),
        NewsSource("interconnects", "Interconnects", "interconnects.ai", "ai", "https://www.interconnects.ai/feed", weightDenominator = 10, maxItems = 10, shelfLifeDays = 21),
        NewsSource("raschka", "Ahead of AI (Raschka)", "magazine.sebastianraschka.com", "ai", "https://magazine.sebastianraschka.com/feed", weightDenominator = 8, maxItems = 10, shelfLifeDays = 30),
        // Opt-in longform, research and data sources (economy)
        NewsSource("noahpinion", "Noahpinion", "noahpinion.substack.com", "economy", "https://noahpinion.substack.com/feed", weightDenominator = 10, maxItems = 10, shelfLifeDays = 14),
        NewsSource("construction", "Construction Physics", "constructionphysics.substack.com", "economy", "https://constructionphysics.substack.com/feed", weightDenominator = 10, maxItems = 10, shelfLifeDays = 21),
        NewsSource("sahm", "Stay-At-Home Macro", "stayathomemacro.substack.com", "economy", "https://stayathomemacro.substack.com/feed", weightDenominator = 6, maxItems = 8, shelfLifeDays = 45),
        // Opt-in longform, research and data sources (finance)
        NewsSource("damodaran", "Musings on Markets", "aswathdamodaran.blogspot.com", "finance", "https://aswathdamodaran.blogspot.com/feeds/posts/default", weightDenominator = 8, maxItems = 12, shelfLifeDays = 45),
        NewsSource("bankunder", "Bank Underground", "bankunderground.co.uk", "finance", "https://bankunderground.co.uk/feed/", weightDenominator = 8, maxItems = 10, shelfLifeDays = 30),
        NewsSource("libertyfed", "Liberty Street Economics", "libertystreeteconomics.newyorkfed.org", "finance", "https://libertystreeteconomics.newyorkfed.org/feed/", weightDenominator = 10, maxItems = 12, shelfLifeDays = 30),
        NewsSource("ofdollars", "Of Dollars and Data", "ofdollarsanddata.com", "finance", "https://ofdollarsanddata.com/feed", weightDenominator = 10, maxItems = 10, shelfLifeDays = 14),
        // Opt-in longform, research and data sources (environment)
        NewsSource("yale360", "Yale Environment 360", "e360.yale.edu", "environment", "https://e360.yale.edu/feed.xml", weightDenominator = 12, maxItems = 12, shelfLifeDays = 10),
        NewsSource("canary", "Canary Media", "canarymedia.com", "environment", "https://www.canarymedia.com/rss", weightDenominator = 12, maxItems = 12, shelfLifeDays = 7),
        NewsSource("grist", "Grist", "grist.org", "environment", "https://grist.org/feed/", weightDenominator = 10, maxItems = 10, shelfLifeDays = 14),
        NewsSource("carbontracker", "Carbon Tracker", "carbontracker.org", "environment", "https://carbontracker.org/feed/", weightDenominator = 6, maxItems = 8, shelfLifeDays = 45),
        NewsSource("hannahritchie", "By the Numbers (Ritchie)", "hannahritchie.substack.com", "environment", "https://hannahritchie.substack.com/feed", weightDenominator = 6, maxItems = 8, shelfLifeDays = 45),
        // Opt-in longform, research and data sources (auto)
        NewsSource("fraunhoferbat", "Fraunhofer Battery Update", "isi.fraunhofer.de", "auto", "https://www.isi.fraunhofer.de/en/rss/batterie-update.rss", weightDenominator = 8, maxItems = 8, shelfLifeDays = 45),
        NewsSource("bnefinsights", "BloombergNEF Insights", "about.bnef.com", "auto", "https://about.bnef.com/insights/feed/", weightDenominator = 8, maxItems = 10, shelfLifeDays = 30),
        NewsSource("intercalation", "Intercalation Station", "intercalationstation.substack.com", "auto", "https://intercalationstation.substack.com/feed", weightDenominator = 6, maxItems = 8, shelfLifeDays = 45),
        NewsSource("autopian", "The Autopian", "theautopian.com", "auto", "https://www.theautopian.com/feed/", weightDenominator = 10, maxItems = 10, shelfLifeDays = 5),
        // Opt-in longform, research and data sources (health)
        NewsSource("kffresearch", "KFF Research", "kff.org", "health", "https://www.kff.org/feed/", weightDenominator = 10, maxItems = 12, shelfLifeDays = 21),
        NewsSource("sbm", "Science-Based Medicine", "sciencebasedmedicine.org", "health", "https://sciencebasedmedicine.org/feed/", weightDenominator = 10, maxItems = 12, shelfLifeDays = 10),
        // Opt-in longform, research and data sources (science)
        NewsSource("knowable", "Knowable Magazine", "knowablemagazine.org", "science", "https://knowablemagazine.org/rss", weightDenominator = 10, maxItems = 12, shelfLifeDays = 30),
        NewsSource("nautilus", "Nautilus", "nautil.us", "science", "https://nautil.us/feed/", weightDenominator = 10, maxItems = 10, shelfLifeDays = 7),
        NewsSource("aeon", "Aeon Essays", "aeon.co", "science", "https://aeon.co/feed", weightDenominator = 10, maxItems = 12, shelfLifeDays = 14),
        NewsSource("wiprogress", "Works in Progress", "worksinprogress.substack.com", "science", "https://worksinprogress.substack.com/feed", weightDenominator = 10, maxItems = 12, shelfLifeDays = 14),
        NewsSource("asimov", "Asimov Press", "asimov.press", "science", "https://www.asimov.press/feed", weightDenominator = 6, maxItems = 8, shelfLifeDays = 45),
        NewsSource("asterisk", "Asterisk Magazine", "asteriskmag.com", "science", "https://asteriskmag.com/feed", weightDenominator = 6, maxItems = 8, shelfLifeDays = 45),
        NewsSource("undark", "Undark Magazine", "undark.org", "science", "https://undark.org/feed/", weightDenominator = 10, maxItems = 10, shelfLifeDays = 7),
        // Opt-in longform, research and data sources (design)
        NewsSource("marginalian", "The Marginalian", "themarginalian.org", "design", "https://www.themarginalian.org/feed/", weightDenominator = 10, maxItems = 10, shelfLifeDays = 7),
        NewsSource("core77", "Core77", "core77.com", "design", "https://www.core77.com/feed", weightDenominator = 10, maxItems = 10, shelfLifeDays = 7),
        // Opt-in longform, research and data sources (lifestyle)
        NewsSource("psyche", "Psyche Magazine", "psyche.co", "lifestyle", "https://psyche.co/feed", weightDenominator = 10, maxItems = 10, shelfLifeDays = 14),
    )

    val BY_ID: Map<String, NewsSource> = ALL.associateBy { it.id }

    /** Outlets added in 1.1.0; also enabled when upgrading an existing install. */
    val ADDED_IN_V2: Set<String> = setOf(
        "france24", "skynews", "cbc", "abcau", "ht", "news18", "tv9gujarati",
        "verge", "engadget", "androidauthority", "marketwatch", "nasa", "physorg",
    )

    /** Requested specialist and health feeds, enabled when upgrading to 1.3.0. */
    val ADDED_IN_V3: Set<String> = setOf(
        "openai", "etai", "mitai", "deepmind", "googleresearch", "huggingface",
        "marktechpost", "thedecoder", "ieeecomputing", "scidailycs",
        "eteconomy", "minteconomy", "hindueconomy", "bseconomy",
        "mongabayindia", "carbonbrief", "hinduenvironment", "guardianenvironment",
        "etauto", "rushlane", "motorbeam", "gaadiwaadi", "autoevindia", "indiatvauto",
        "etwealth", "etinvest", "mintmoney", "valueresearch", "freefincal", "jagoinvestor",
        "basunivesh", "stableinvestor",
        "bbchealth", "hinduhealth", "nprhealth", "scidailyhealth", "medicalxpress",
        "guardianhealth", "iehealth",
    )

    /** Finance blogs and EVreporter requested in 1.3.4, enabled when upgrading. */
    val ADDED_IN_V4: Set<String> = setOf(
        "evreporter", "finshots", "kuvera", "myinvestmentideas", "jhunjhunwala",
        "safalniveshak", "marcellus", "fundsindia", "personalfinanceplan",
    )

    /** Image-rich outlets added in 1.4.4, enabled when upgrading. */
    val ADDED_IN_V5: Set<String> = setOf(
        "abcnews", "elpaisenglish", "japantimes", "thefederal", "googleai",
        "electrek", "evtechnews", "mongabay", "yaleclimate", "statnews",
        "forbesbiz", "fortune", "sciencenews", "mitnews",
    )

    /** Extra directory feeds are installed but opt-in, preserving a bounded default refresh load. */
    val OPTIONAL_IN_V3: Set<String> = setOf(
        "bbctop", "nytworld", "nythome", "hinduhome", "iefront", "indiatodayindia",
        "indiatodaylatest", "theprintindia", "cnbcinvesting", "cnbcfinance", "nytbusiness",
        "fastcompany", "ettop", "mintmarkets", "techcrunch", "techcrunchai", "arsai",
        "mittechreview", "siliconangle", "infoworld", "computerworld", "ninetofivemac",
        "nasaimages", "spacecom", "scientificamerican", "livescience", "quanta", "physorgearth",
        "bbcscience", "smithsonian", "variety", "hollywoodreporter", "deadline", "indiewire",
        "rollingstone", "billboard", "pitchfork", "nme", "collider", "bbcentertainment",
        "dezeen", "dezeenarchitecture", "archdaily", "colossal", "petapixel", "fstoppers",
        "yankodesign", "designboom", "creativebloq", "bonappetit", "minimalistbaker",
        "smittenkitchen", "vegrecipesindia", "atlasobscura", "lifehacker", "htlifestyle",
        "ielifestyle", "apartmenttherapy", "nomadicmatt",
    )

    /** Additional image-rich design, culture and food feeds; opt-in like other directory feeds. */
    val OPTIONAL_IN_V5: Set<String> = setOf(
        "creativeboom", "designmilk", "wallpaper", "avclub",
        "101cookbooks", "justonecookbook", "thewoksoflife", "eater",
    )

    /** Long-form data, research and investigative publications; opt-in with extended shelf life. */
    val OPTIONAL_IN_V6: Set<String> = setOf(
        "owid", "propublica", "icij", "bellingcat", "guardianlongread", "pudding",
        "noema", "convglobal", "dataforindia", "frontline", "sandeshopinion", "dboriginal",
        "restofworld", "themarkup", "krebs", "eff", "convtech", "epochai",
        "bair", "interconnects", "raschka", "noahpinion", "construction", "sahm",
        "damodaran", "bankunder", "libertyfed", "ofdollars", "yale360", "canary",
        "grist", "carbontracker", "hannahritchie", "fraunhoferbat", "bnefinsights", "intercalation",
        "autopian", "kffresearch", "sbm", "knowable", "nautilus", "aeon",
        "wiprogress", "asimov", "asterisk", "undark", "marginalian", "core77",
        "psyche"
    )

    val DEFAULT_ENABLED: Set<String> = ALL.map { it.id }
        .filterNot {
            it == "time" || it == "scmp" || it == "globalnews" ||
                it in OPTIONAL_IN_V3 || it in OPTIONAL_IN_V5 || it in OPTIONAL_IN_V6
        }.toSet()
    val CATEGORY_ORDER: List<String> = listOf(
        "world", "india", "gujarat", "tech", "ai", "economy", "environment", "auto",
        "finance", "health", "business", "science", "entertainment", "design", "lifestyle",
    )
}

/** One headline. Cluster members have an empty cluster of their own (kept JSON-safe). */
data class Story(
    val id: String,
    val title: String,
    val url: String,
    val thumb: String = "",
    val src: String,
    val srcId: String,
    val cat: String,
    val summary: String = "",
    val key: String = "",
    val pts: Int = 0,
    val rank: Double = 0.0,
    val w: Double = 0.0,
    val time: Long = 0L,
    val cluster: List<Story> = emptyList(),
    val muted: Boolean = false,
) {
    val clusterCount: Int get() = if (cluster.size > 1) cluster.size else 0
}

/** A clustered story is one read item even when its representative outlet URL changes. */
fun Story.isRead(readIds: Set<String>): Boolean =
    id in readIds || cluster.any { it.id in readIds }

fun Story.readIdentityIds(): List<String> =
    (listOf(id) + cluster.map { it.id }).distinct()

data class FeedHealth(
    val sourceId: String,
    val ok: Boolean,
    val code: Int = 0,
    val error: String = "",
    val fetchedAt: Long = 0L,
)

data class CachedFeed(
    val sourceId: String,
    val stories: List<Story>,
    val health: FeedHealth,
    val etag: String = "",
    val lastModified: String = "",
    val raw: String = "",
)

object ArticleBlockType {
    const val PARAGRAPH = 0
    const val HEADING = 1
    const val QUOTE = 2
    const val CODE = 3
    const val IMAGE = 4
}

data class ArticleBlock(
    val type: Int,
    val text: String = "",
    val imageUrl: String = "",
    val caption: String = "",
)

data class CachedArticle(
    val id: String,
    val url: String,
    val title: String,
    val blocks: List<ArticleBlock>,
    val fetchedAt: Long,
) {
    val plainText: String
        get() = blocks.filter { it.type != ArticleBlockType.IMAGE }
            .joinToString("\n\n") { it.text }
            .trim()
}

data class Highlight(
    val articleId: String,
    val blockIndex: Int,
    val text: String,
    val note: String,
    val createdAt: Long,
)

data class ReadStats(
    val day: String = "",
    val count: Int = 0,
    val hist: List<Int> = List(7) { 0 },
)

/** Explicit JSON (rather than reflection) keeps saved state small and versionable. */
object StoryJson {
    fun toJson(s: Story, includeCluster: Boolean = false): JSONObject {
        val o = JSONObject()
        o.put("id", s.id)
        o.put("title", s.title)
        o.put("url", s.url)
        o.put("thumb", s.thumb)
        o.put("src", s.src)
        o.put("srcId", s.srcId)
        o.put("cat", s.cat)
        o.put("summary", s.summary)
        o.put("key", s.key)
        o.put("pts", s.pts)
        o.put("rank", s.rank)
        o.put("w", s.w)
        o.put("time", s.time)
        if (includeCluster && s.cluster.isNotEmpty()) {
            val a = JSONArray()
            s.cluster.forEach { a.put(toJson(it, includeCluster = false)) }
            o.put("cluster", a)
        }
        return o
    }

    fun fromJson(o: JSONObject): Story {
        val cluster = mutableListOf<Story>()
        o.optJSONArray("cluster")?.let { a ->
            for (i in 0 until a.length()) {
                a.optJSONObject(i)?.let { cluster.add(fromJson(it)) }
            }
        }
        return Story(
            id = o.optString("id"),
            title = o.optString("title"),
            url = o.optString("url"),
            thumb = o.optString("thumb"),
            src = o.optString("src"),
            srcId = o.optString("srcId"),
            cat = o.optString("cat"),
            summary = o.optString("summary"),
            key = o.optString("key"),
            pts = o.optInt("pts"),
            rank = o.optDouble("rank"),
            w = o.optDouble("w"),
            time = o.optLong("time"),
            cluster = cluster,
        )
    }

    fun listToJson(stories: List<Story>, includeCluster: Boolean = false): String {
        val a = JSONArray()
        stories.forEach { a.put(toJson(it, includeCluster)) }
        return a.toString()
    }

    fun listFromJson(text: String?): List<Story> {
        if (text.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(text)
            buildList {
                for (i in 0 until a.length()) {
                    a.optJSONObject(i)?.let { add(fromJson(it)) }
                }
            }
        } catch (e: Exception) {
            Diagnostics.warn("Data", "discarding malformed saved stories", e)
            emptyList()
        }
    }
}
