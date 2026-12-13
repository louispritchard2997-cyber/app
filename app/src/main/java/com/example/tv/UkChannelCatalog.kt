package com.example.tv

object UkChannelCatalog {
  private val FREEVIEW_ONLY = setOf(ChannelPlatform.FREEVIEW)
  private val SKY_ONLY = setOf(ChannelPlatform.SKY)
  private val BOTH = setOf(ChannelPlatform.FREEVIEW, ChannelPlatform.SKY)

  private const val BBC_RED = 0xFFD93848
  private const val ITV_TEAL = 0xFF00B4A6
  private const val C4_PURPLE = 0xFF8C52FF
  private const val C5_CYAN = 0xFF28B5F4
  private const val SKY_BLUE = 0xFF3B9EFF
  private const val SPORTS_GREEN = 0xFF22C55E
  private const val CINEMA_GOLD = 0xFFFFB74D
  private const val NEWS_AMBER = 0xFFF97316
  private const val DOCS_INDIGO = 0xFF6366F1
  private const val KIDS_PINK = 0xFFEC4899
  private const val MUSIC_VIOLET = 0xFFA855F7

  val allChannels: List<UkChannel> =
    listOf(
      // Core UK Terrestrial / Freeview + Sky Main Channels
      ch("bbc_one", "BBC One", ChannelCategory.ENTERTAINMENT, BOTH, 1, 101, BBC_RED, listOf("BBC One", "BBC 1", "BBC One HD", "BBC One London")),
      ch("bbc_two", "BBC Two", ChannelCategory.ENTERTAINMENT, BOTH, 2, 102, BBC_RED, listOf("BBC Two", "BBC 2", "BBC Two HD")),
      ch("itv1", "ITV1", ChannelCategory.ENTERTAINMENT, BOTH, 3, 103, ITV_TEAL, listOf("ITV1", "ITV", "ITV1 HD", "ITV1 London")),
      ch("channel_4", "Channel 4", ChannelCategory.ENTERTAINMENT, BOTH, 4, 104, C4_PURPLE, listOf("Channel 4", "Channel 4 HD", "C4")),
      ch("channel_5", "Channel 5", ChannelCategory.ENTERTAINMENT, BOTH, 5, 105, C5_CYAN, listOf("Channel 5", "Channel 5 HD", "5")),
      ch("itv2", "ITV2", ChannelCategory.ENTERTAINMENT, BOTH, 6, 118, ITV_TEAL, listOf("ITV2", "ITV2 HD")),
      ch("bbc_four", "BBC Four", ChannelCategory.ENTERTAINMENT, BOTH, 9, 116, BBC_RED, listOf("BBC Four", "BBC 4", "BBC Four HD")),
      ch("itv3", "ITV3", ChannelCategory.ENTERTAINMENT, BOTH, 10, 119, ITV_TEAL, listOf("ITV3", "ITV3 HD")),
      ch("sky_mix", "Sky Mix", ChannelCategory.ENTERTAINMENT, BOTH, 11, 151, SKY_BLUE, listOf("Sky Mix", "Pick")),
      ch("quest", "Quest", ChannelCategory.ENTERTAINMENT, BOTH, 12, 144, DOCS_INDIGO, listOf("Quest", "Quest HD")),
      ch("e4", "E4", ChannelCategory.ENTERTAINMENT, BOTH, 13, 135, C4_PURPLE, listOf("E4", "E4 HD")),
      ch("film4", "Film4", ChannelCategory.MOVIES, BOTH, 14, 313, CINEMA_GOLD, listOf("Film4", "Film4 HD")),
      ch("really", "Really", ChannelCategory.ENTERTAINMENT, BOTH, 17, 142, ITV_TEAL, listOf("Really")),
      ch("more4", "More4", ChannelCategory.ENTERTAINMENT, BOTH, 18, 136, C4_PURPLE, listOf("More4", "More4 HD")),
      ch("u_dave", "U&Dave", ChannelCategory.ENTERTAINMENT, BOTH, 19, 111, SKY_BLUE, listOf("U&Dave", "Dave", "Dave HD")),
      ch("u_drama", "U&Drama", ChannelCategory.ENTERTAINMENT, BOTH, 20, 143, SKY_BLUE, listOf("U&Drama", "Drama")),
      ch("5usa", "5USA", ChannelCategory.ENTERTAINMENT, BOTH, 21, 141, C5_CYAN, listOf("5USA", "5 USA")),
      ch("bbc_three", "BBC Three", ChannelCategory.ENTERTAINMENT, BOTH, 23, 115, BBC_RED, listOf("BBC Three", "BBC 3", "BBC Three HD")),
      ch("u_w", "U&W", ChannelCategory.ENTERTAINMENT, BOTH, 25, 132, SKY_BLUE, listOf("U&W", "W")),
      ch("itv4", "ITV4", ChannelCategory.SPORTS, BOTH, 26, 120, ITV_TEAL, listOf("ITV4", "ITV4 HD")),
      ch("u_yesterday", "U&Yesterday", ChannelCategory.DOCUMENTARIES, BOTH, 27, 155, DOCS_INDIGO, listOf("U&Yesterday", "Yesterday")),
      ch("itvbe", "ITVBe", ChannelCategory.ENTERTAINMENT, BOTH, 28, 131, ITV_TEAL, listOf("ITVBe", "ITVBe HD")),
      ch("e4_extra", "E4 Extra", ChannelCategory.ENTERTAINMENT, BOTH, 31, 138, C4_PURPLE, listOf("E4 Extra")),
      ch("5star", "5STAR", ChannelCategory.ENTERTAINMENT, BOTH, 32, 128, C5_CYAN, listOf("5STAR", "5Star")),
      ch("5action", "5ACTION", ChannelCategory.ENTERTAINMENT, BOTH, 33, 150, C5_CYAN, listOf("5ACTION", "5Action")),
      ch("great_movies", "Great! Movies", ChannelCategory.MOVIES, BOTH, 34, 321, CINEMA_GOLD, listOf("GREAT! movies", "Great! Movies", "Sony Movies")),
      ch("sky_arts", "Sky Arts", ChannelCategory.ENTERTAINMENT, BOTH, 36, 130, SKY_BLUE, listOf("Sky Arts", "Sky Arts HD")),
      ch("dmax", "DMAX", ChannelCategory.ENTERTAINMENT, BOTH, 39, 169, DOCS_INDIGO, listOf("DMAX")),
      ch("quest_red", "Quest Red", ChannelCategory.ENTERTAINMENT, BOTH, 40, 149, DOCS_INDIGO, listOf("Quest Red")),
      ch("legend", "Legend", ChannelCategory.MOVIES, BOTH, 41, 148, CINEMA_GOLD, listOf("Legend", "Horror Channel")),
      ch("great_action", "Great! Action", ChannelCategory.MOVIES, BOTH, 42, 323, CINEMA_GOLD, listOf("GREAT! action", "Great! Action")),
      ch("food_network", "Food Network", ChannelCategory.ENTERTAINMENT, BOTH, 43, 140, ITV_TEAL, listOf("Food Network")),
      ch("hgtv", "HGTV", ChannelCategory.ENTERTAINMENT, BOTH, 44, 158, ITV_TEAL, listOf("HGTV")),
      ch("5select", "5SELECT", ChannelCategory.ENTERTAINMENT, BOTH, 46, 140, C5_CYAN, listOf("5SELECT", "5Select")),
      ch("challenge", "Challenge", ChannelCategory.ENTERTAINMENT, BOTH, 48, 145, SKY_BLUE, listOf("Challenge")),
      ch("4seven", "4seven", ChannelCategory.ENTERTAINMENT, BOTH, 49, 137, C4_PURPLE, listOf("4seven")),
      ch("great_tv", "Great! TV", ChannelCategory.ENTERTAINMENT, BOTH, 50, 157, C4_PURPLE, listOf("GREAT! tv", "Great! TV")),
      ch("thats_tv", "That's TV", ChannelCategory.ENTERTAINMENT, BOTH, 56, 178, NEWS_AMBER, listOf("That's TV", "Thats TV")),
      ch("blaze", "Blaze", ChannelCategory.DOCUMENTARIES, BOTH, 64, 164, DOCS_INDIGO, listOf("Blaze")),
      ch("talking_pictures", "Talking Pictures TV", ChannelCategory.MOVIES, BOTH, 82, 328, CINEMA_GOLD, listOf("Talking Pictures TV", "Talking Pictures")),
      ch("together_tv", "Together TV", ChannelCategory.DOCUMENTARIES, FREEVIEW_ONLY, 83, null, DOCS_INDIGO, listOf("Together TV")),
      ch("pbs_america", "PBS America", ChannelCategory.DOCUMENTARIES, BOTH, 84, 174, DOCS_INDIGO, listOf("PBS America")),

      // Sky Entertainment
      ch("sky_showcase", "Sky Showcase", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 106, SKY_BLUE, listOf("Sky Showcase", "Sky Showcase HD")),
      ch("sky_witness", "Sky Witness", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 107, SKY_BLUE, listOf("Sky Witness", "Sky Witness HD")),
      ch("sky_atlantic", "Sky Atlantic", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 108, SKY_BLUE, listOf("Sky Atlantic", "Sky Atlantic HD")),
      ch("u_alibi", "U&Alibi", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 109, SKY_BLUE, listOf("U&Alibi", "Alibi")),
      ch("u_gold", "U&Gold", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 110, CINEMA_GOLD, listOf("U&Gold", "Gold")),
      ch("comedy_central", "Comedy Central", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 112, C4_PURPLE, listOf("Comedy Central", "Comedy Central HD")),
      ch("sky_max", "Sky Max", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 113, SKY_BLUE, listOf("Sky Max", "Sky Max HD")),
      ch("sky_comedy", "Sky Comedy", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 114, SKY_BLUE, listOf("Sky Comedy", "Sky Comedy HD")),
      ch("e_entertainment", "E!", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 124, KIDS_PINK, listOf("E!", "E! Entertainment")),
      ch("mtv", "MTV", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 126, MUSIC_VIOLET, listOf("MTV", "MTV UK")),
      ch("comedy_central_extra", "Comedy Central Extra", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 127, C4_PURPLE, listOf("Comedy Central Extra")),
      ch("tlc", "TLC", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 133, KIDS_PINK, listOf("TLC", "TLC HD")),
      ch("sky_scifi", "Sky Sci-Fi", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 139, SKY_BLUE, listOf("Sky Sci-Fi", "Syfy")),
      ch("sky_replay", "Sky Replay", ChannelCategory.ENTERTAINMENT, SKY_ONLY, null, 145, SKY_BLUE, listOf("Sky Replay")),
      ch("u_eden", "U&Eden", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 166, DOCS_INDIGO, listOf("U&Eden", "Eden")),

      // Sky Sports, TNT Sports & Live UK Sports
      ch("sky_sports_main_event", "Sky Sports Main Event", ChannelCategory.SPORTS, SKY_ONLY, null, 401, SPORTS_GREEN, listOf("Sky Sports Main Event", "Sky Sports ME")),
      ch("sky_sports_premier_league", "Sky Sports Premier League", ChannelCategory.SPORTS, SKY_ONLY, null, 402, SPORTS_GREEN, listOf("Sky Sports Premier League", "Sky Sports PL")),
      ch("sky_sports_football", "Sky Sports Football", ChannelCategory.SPORTS, SKY_ONLY, null, 403, SPORTS_GREEN, listOf("Sky Sports Football")),
      ch("sky_sports_plus", "Sky Sports+", ChannelCategory.SPORTS, SKY_ONLY, null, 404, SPORTS_GREEN, listOf("Sky Sports+", "Sky Sports Plus", "Sky Sports Arena")),
      ch("sky_sports_cricket", "Sky Sports Cricket", ChannelCategory.SPORTS, SKY_ONLY, null, 405, SPORTS_GREEN, listOf("Sky Sports Cricket")),
      ch("sky_sports_golf", "Sky Sports Golf", ChannelCategory.SPORTS, SKY_ONLY, null, 406, SPORTS_GREEN, listOf("Sky Sports Golf")),
      ch("sky_sports_f1", "Sky Sports F1", ChannelCategory.SPORTS, SKY_ONLY, null, 407, SPORTS_GREEN, listOf("Sky Sports F1", "Sky Sports Formula 1")),
      ch("sky_sports_tennis", "Sky Sports Tennis", ChannelCategory.SPORTS, SKY_ONLY, null, 408, SPORTS_GREEN, listOf("Sky Sports Tennis")),
      ch("sky_sports_action", "Sky Sports Action", ChannelCategory.SPORTS, SKY_ONLY, null, 409, SPORTS_GREEN, listOf("Sky Sports Action", "Sky Sports NFL")),
      ch("sky_sports_news", "Sky Sports News", ChannelCategory.SPORTS, SKY_ONLY, null, 409, SPORTS_GREEN, listOf("Sky Sports News", "SSN")),
      ch("tnt_sports_1", "TNT Sports 1", ChannelCategory.SPORTS, SKY_ONLY, null, 410, SPORTS_GREEN, listOf("TNT Sports 1", "BT Sport 1")),
      ch("tnt_sports_2", "TNT Sports 2", ChannelCategory.SPORTS, SKY_ONLY, null, 411, SPORTS_GREEN, listOf("TNT Sports 2", "BT Sport 2")),
      ch("tnt_sports_3", "TNT Sports 3", ChannelCategory.SPORTS, SKY_ONLY, null, 412, SPORTS_GREEN, listOf("TNT Sports 3", "BT Sport 3")),
      ch("eurosport_1", "Eurosport 1", ChannelCategory.SPORTS, SKY_ONLY, null, 413, SPORTS_GREEN, listOf("Eurosport 1", "British Eurosport")),
      ch("eurosport_2", "Eurosport 2", ChannelCategory.SPORTS, SKY_ONLY, null, 414, SPORTS_GREEN, listOf("Eurosport 2")),
      ch("tnt_sports_4", "TNT Sports 4", ChannelCategory.SPORTS, SKY_ONLY, null, 414, SPORTS_GREEN, listOf("TNT Sports 4", "BT Sport 4")),
      ch("sky_sports_racing", "Sky Sports Racing", ChannelCategory.SPORTS, SKY_ONLY, null, 415, SPORTS_GREEN, listOf("Sky Sports Racing", "At The Races")),
      ch("sky_sports_mix", "Sky Sports Mix", ChannelCategory.SPORTS, SKY_ONLY, null, 416, SPORTS_GREEN, listOf("Sky Sports Mix")),
      ch("premier_sports_1", "Premier Sports 1", ChannelCategory.SPORTS, SKY_ONLY, null, 419, SPORTS_GREEN, listOf("Premier Sports 1")),
      ch("premier_sports_2", "Premier Sports 2", ChannelCategory.SPORTS, SKY_ONLY, null, 420, SPORTS_GREEN, listOf("Premier Sports 2")),
      ch("racing_tv", "Racing TV", ChannelCategory.SPORTS, SKY_ONLY, null, 424, SPORTS_GREEN, listOf("Racing TV", "Racing UK")),

      // Sky Cinema & Movies
      ch("sky_cinema_premiere", "Sky Cinema Premiere", ChannelCategory.MOVIES, SKY_ONLY, null, 301, CINEMA_GOLD, listOf("Sky Cinema Premiere", "Sky Premiere")),
      ch("sky_cinema_select", "Sky Cinema Select", ChannelCategory.MOVIES, SKY_ONLY, null, 302, CINEMA_GOLD, listOf("Sky Cinema Select")),
      ch("sky_cinema_hits", "Sky Cinema Hits", ChannelCategory.MOVIES, SKY_ONLY, null, 303, CINEMA_GOLD, listOf("Sky Cinema Hits")),
      ch("sky_cinema_family", "Sky Cinema Family", ChannelCategory.MOVIES, SKY_ONLY, null, 304, CINEMA_GOLD, listOf("Sky Cinema Family")),
      ch("sky_cinema_animation", "Sky Cinema Animation", ChannelCategory.MOVIES, SKY_ONLY, null, 305, CINEMA_GOLD, listOf("Sky Cinema Animation")),
      ch("sky_cinema_action", "Sky Cinema Action", ChannelCategory.MOVIES, SKY_ONLY, null, 306, CINEMA_GOLD, listOf("Sky Cinema Action")),
      ch("sky_cinema_greats", "Sky Cinema Greats", ChannelCategory.MOVIES, SKY_ONLY, null, 307, CINEMA_GOLD, listOf("Sky Cinema Greats")),
      ch("sky_cinema_comedy", "Sky Cinema Comedy", ChannelCategory.MOVIES, SKY_ONLY, null, 308, CINEMA_GOLD, listOf("Sky Cinema Comedy")),
      ch("sky_cinema_thriller", "Sky Cinema Thriller", ChannelCategory.MOVIES, SKY_ONLY, null, 309, CINEMA_GOLD, listOf("Sky Cinema Thriller")),
      ch("sky_cinema_drama", "Sky Cinema Drama", ChannelCategory.MOVIES, SKY_ONLY, null, 310, CINEMA_GOLD, listOf("Sky Cinema Drama")),
      ch("sky_cinema_scifi", "Sky Cinema Sci-Fi & Horror", ChannelCategory.MOVIES, SKY_ONLY, null, 311, CINEMA_GOLD, listOf("Sky Cinema Sci-Fi", "Sky Cinema Sci-Fi & Horror")),

      // News
      ch("bbc_news", "BBC News", ChannelCategory.NEWS, BOTH, 231, 503, NEWS_AMBER, listOf("BBC News", "BBC News HD")),
      ch("bbc_parliament", "BBC Parliament", ChannelCategory.NEWS, BOTH, 232, 504, NEWS_AMBER, listOf("BBC Parliament")),
      ch("sky_news", "Sky News", ChannelCategory.NEWS, BOTH, 233, 501, NEWS_AMBER, listOf("Sky News", "Sky News HD")),
      ch("gb_news", "GB News", ChannelCategory.NEWS, BOTH, 236, 512, NEWS_AMBER, listOf("GB News")),
      ch("bloomberg_tv", "Bloomberg TV", ChannelCategory.NEWS, SKY_ONLY, null, 502, NEWS_AMBER, listOf("Bloomberg", "Bloomberg TV")),
      ch("cnbc", "CNBC UK", ChannelCategory.NEWS, SKY_ONLY, null, 505, NEWS_AMBER, listOf("CNBC", "CNBC Europe")),
      ch("cnn", "CNN", ChannelCategory.NEWS, SKY_ONLY, null, 506, NEWS_AMBER, listOf("CNN", "CNN International")),
      ch("euronews", "Euronews", ChannelCategory.NEWS, SKY_ONLY, null, 508, NEWS_AMBER, listOf("Euronews")),
      ch("al_jazeera", "Al Jazeera English", ChannelCategory.NEWS, BOTH, 235, 511, NEWS_AMBER, listOf("Al Jazeera", "Al Jazeera English")),
      ch("talk_tv", "TalkTV", ChannelCategory.NEWS, SKY_ONLY, null, 522, NEWS_AMBER, listOf("TalkTV", "Talk")),

      // Documentaries
      ch("sky_documentaries", "Sky Documentaries", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 121, DOCS_INDIGO, listOf("Sky Documentaries")),
      ch("sky_nature", "Sky Nature", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 122, DOCS_INDIGO, listOf("Sky Nature")),
      ch("sky_history", "Sky History", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 123, DOCS_INDIGO, listOf("Sky History", "History")),
      ch("discovery", "Discovery Channel", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 125, DOCS_INDIGO, listOf("Discovery", "Discovery Channel")),
      ch("national_geographic", "National Geographic", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 129, DOCS_INDIGO, listOf("National Geographic", "Nat Geo")),
      ch("crime_investigation", "Crime + Investigation", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 156, DOCS_INDIGO, listOf("Crime + Investigation", "Crime+Investigation")),
      ch("animal_planet", "Animal Planet", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 162, DOCS_INDIGO, listOf("Animal Planet")),
      ch("nat_geo_wild", "Nat Geo Wild", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 163, DOCS_INDIGO, listOf("Nat Geo Wild")),
      ch("discovery_science", "Discovery Science", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 165, DOCS_INDIGO, listOf("Discovery Science")),
      ch("discovery_history", "Discovery History", ChannelCategory.DOCUMENTARIES, SKY_ONLY, null, 167, DOCS_INDIGO, listOf("Discovery History")),

      // Kids
      ch("cbbc", "CBBC", ChannelCategory.KIDS, BOTH, 201, 613, KIDS_PINK, listOf("CBBC", "CBBC HD")),
      ch("cbeebies", "CBeebies", ChannelCategory.KIDS, BOTH, 202, 614, KIDS_PINK, listOf("CBeebies", "CBeebies HD")),
      ch("pop", "Pop", ChannelCategory.KIDS, BOTH, 205, 615, KIDS_PINK, listOf("POP", "Pop")),
      ch("tiny_pop", "Tiny Pop", ChannelCategory.KIDS, BOTH, 207, 617, KIDS_PINK, listOf("Tiny Pop")),
      ch("cartoon_network", "Cartoon Network", ChannelCategory.KIDS, SKY_ONLY, null, 601, KIDS_PINK, listOf("Cartoon Network")),
      ch("boomerang", "Boomerang", ChannelCategory.KIDS, SKY_ONLY, null, 603, KIDS_PINK, listOf("Boomerang")),
      ch("nickelodeon", "Nickelodeon", ChannelCategory.KIDS, SKY_ONLY, null, 604, KIDS_PINK, listOf("Nickelodeon")),
      ch("nicktoons", "Nicktoons", ChannelCategory.KIDS, SKY_ONLY, null, 605, KIDS_PINK, listOf("Nicktoons")),
      ch("nick_jr", "Nick Jr.", ChannelCategory.KIDS, SKY_ONLY, null, 606, KIDS_PINK, listOf("Nick Jr.", "Nick Jr")),
      ch("sky_kids", "Sky Kids", ChannelCategory.KIDS, SKY_ONLY, null, 609, KIDS_PINK, listOf("Sky Kids")),
      ch("cartoonito", "Cartoonito", ChannelCategory.KIDS, SKY_ONLY, null, 610, KIDS_PINK, listOf("Cartoonito")),

      // Music
      ch("thats_music", "That's Music", ChannelCategory.MUSIC, FREEVIEW_ONLY, 75, null, MUSIC_VIOLET, listOf("That's Music")),
      ch("mtv_music", "MTV Music", ChannelCategory.MUSIC, SKY_ONLY, null, 350, MUSIC_VIOLET, listOf("MTV Music")),
      ch("mtv_90s", "MTV 90s", ChannelCategory.MUSIC, SKY_ONLY, null, 352, MUSIC_VIOLET, listOf("MTV 90s")),
      ch("mtv_80s", "MTV 80s", ChannelCategory.MUSIC, SKY_ONLY, null, 353, MUSIC_VIOLET, listOf("MTV 80s")),
      ch("now_70s", "Now 70s", ChannelCategory.MUSIC, SKY_ONLY, null, 356, MUSIC_VIOLET, listOf("NOW 70s", "Now 70s")),
      ch("now_80s", "Now 80s", ChannelCategory.MUSIC, SKY_ONLY, null, 357, MUSIC_VIOLET, listOf("NOW 80s", "Now 80s")),
      ch("now_90s", "Now 90s & 00s", ChannelCategory.MUSIC, SKY_ONLY, null, 358, MUSIC_VIOLET, listOf("NOW 90s", "Now 90s & 00s")),
      ch("clubland_tv", "Clubland TV", ChannelCategory.MUSIC, SKY_ONLY, null, 360, MUSIC_VIOLET, listOf("Clubland TV")),

      // UK Nations & Regional
      ch("bbc_one_scotland", "BBC One Scotland", ChannelCategory.REGIONAL, BOTH, 1, 101, BBC_RED, listOf("BBC One Scotland")),
      ch("bbc_one_wales", "BBC One Wales", ChannelCategory.REGIONAL, BOTH, 1, 101, BBC_RED, listOf("BBC One Wales")),
      ch("bbc_one_ni", "BBC One Northern Ireland", ChannelCategory.REGIONAL, BOTH, 1, 101, BBC_RED, listOf("BBC One Northern Ireland", "BBC One NI")),
      ch("bbc_scotland", "BBC Scotland", ChannelCategory.REGIONAL, BOTH, 9, 115, BBC_RED, listOf("BBC Scotland")),
      ch("bbc_alba", "BBC Alba", ChannelCategory.REGIONAL, BOTH, 7, 117, BBC_RED, listOf("BBC Alba", "BBC ALBA")),
      ch("stv", "STV", ChannelCategory.REGIONAL, BOTH, 3, 103, ITV_TEAL, listOf("STV", "STV HD")),
      ch("utv", "UTV", ChannelCategory.REGIONAL, BOTH, 3, 103, ITV_TEAL, listOf("UTV", "UTV HD")),
      ch("s4c", "S4C", ChannelCategory.REGIONAL, BOTH, 4, 104, C4_PURPLE, listOf("S4C", "S4C HD")),
    )

  private fun ch(
    id: String,
    name: String,
    category: ChannelCategory,
    platforms: Set<ChannelPlatform>,
    freeviewNumber: Int?,
    skyNumber: Int?,
    accentColorHex: Long,
    epgAliases: List<String>,
  ): UkChannel {
    return UkChannel(
      id = id,
      name = name,
      searchTerm = name,
      category = category,
      platforms = platforms,
      freeviewNumber = freeviewNumber,
      skyNumber = skyNumber,
      accentColorHex = accentColorHex,
      epgAliases = epgAliases,
    )
  }
}
