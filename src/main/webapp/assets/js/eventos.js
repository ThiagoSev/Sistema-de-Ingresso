const events = [
  {
    id: 1, title: "Festival Som & Cidade", category: "Música e cultura",
    description: "Uma noite para celebrar a música, descobrir novos artistas e curtir experiências inesquecíveis.",
    date: "18 de abril de 2027", time: "16h às 23h", location: "Parque de Eventos, Campinas – SP",
    fullDescription: "Prepare-se para uma experiência cheia de música e energia! O Festival Som & Cidade reúne artistas de diferentes estilos em uma programação especial, com apresentações ao vivo, espaço gastronômico e atividades para aproveitar com os amigos. Chegue cedo e aproveite cada momento.",
    art: "art-1", symbol: "♫", caption: "Viva a música"
  },
  {
    id: 2, title: "Noite de Cinema ao Ar Livre", category: "Cinema e lazer",
    description: "Uma sessão especial sob as estrelas, com clima aconchegante e muita diversão.",
    date: "25 de abril de 2027", time: "19h às 22h", location: "Praça Central, Paulínia – SP",
    fullDescription: "Que tal assistir a um grande filme ao ar livre? Traga sua companhia, escolha um lugar confortável e aproveite uma noite diferente. O evento conta com área de convivência, opções de alimentação e uma sessão especial em tela gigante.",
    art: "art-2", symbol: "▻", caption: "Uma noite especial"
  },
  {
    id: 3, title: "Feira Criativa & Arte", category: "Arte e criatividade",
    description: "Conheça artistas independentes, produtos autorais e projetos criativos da região.",
    date: "09 de maio de 2027", time: "10h às 18h", location: "Espaço Cultural, Hortolândia – SP",
    fullDescription: "A Feira Criativa & Arte é um encontro para valorizar a criatividade local. Explore produtos feitos à mão, ilustrações, decoração, moda independente e trabalhos de artistas da região. Um espaço para conhecer novas ideias e apoiar pequenos criadores.",
    art: "art-3", symbol: "✳", caption: "Ideias que inspiram"
  },
  {
    id: 4, title: "Festival Sabores do Brasil", category: "Gastronomia",
    description: "Uma viagem pelos sabores brasileiros, com comidas típicas e atrações culturais.",
    date: "22 de maio de 2027", time: "11h às 20h", location: "Centro de Convivência, Campinas – SP",
    fullDescription: "Descubra a diversidade da culinária brasileira em um festival cheio de sabor. O evento reúne pratos típicos de diferentes regiões, sobremesas, bebidas não alcoólicas e apresentações culturais. Uma ótima oportunidade para experimentar novidades e aproveitar o dia.",
    art: "art-4", symbol: "✦", caption: "Sabores e encontros"
  }
];

const grid = document.getElementById("eventsGrid");
const eventsView = document.getElementById("eventsView");
const detailView = document.getElementById("detailView");
const detail = document.getElementById("eventDetail");

function renderEvents() {
  grid.innerHTML = events.map(event => `
    <article class="event-card" tabindex="0" role="button" aria-label="Ver informações de ${event.title}" data-id="${event.id}">
      <div class="event-art ${event.art}">
        <span class="art-symbol">${event.symbol}</span>
        <span class="art-caption">${event.caption}</span>
      </div>
      <div class="event-info">
        <span class="category">${event.category}</span>
        <h3>${event.title}</h3>
        <p class="event-description">${event.description}</p>
        <div class="event-meta">
          <span class="meta-item">▦ ${event.date}</span>
          <span class="meta-item">⌖ ${event.location.split("–")[0].trim()}</span>
        </div>
        <span class="event-arrow">Ver detalhes →</span>
      </div>
    </article>
  `).join("");

  grid.querySelectorAll(".event-card").forEach(card => {
    const open = () => showDetails(Number(card.dataset.id));
    card.addEventListener("click", open);
    card.addEventListener("keydown", e => {
      if (e.key === "Enter" || e.key === " ") { e.preventDefault(); open(); }
    });
  });
}

function showDetails(id) {
  const event = events.find(item => item.id === id);
  if (!event) return;
  detail.innerHTML = `
    <div class="detail-card">
      <div class="detail-art ${event.art}">
        <span class="art-symbol">${event.symbol}</span>
        <span class="art-caption">${event.caption}</span>
      </div>
      <div class="detail-content">
        <span class="category">${event.category}</span>
        <h1>${event.title}<span class="blue-dot">.</span></h1>
        <p class="detail-description">${event.fullDescription}</p>
        <div class="detail-facts">
          <div class="fact"><span class="fact-label">Data</span><span class="fact-value">${event.date}</span></div>
          <div class="fact"><span class="fact-label">Horário</span><span class="fact-value">${event.time}</span></div>
        </div>
        <div class="location-box"><span class="location-pin">⌖</span><span><strong>Local do evento</strong><br>${event.location}</span></div>
        <button class="primary-button" id="buyButton" type="button">Comprar ingresso <span aria-hidden="true">→</span></button>
        <p class="demo-note">Confira as informações antes de continuar para a compra.</p>
      </div>
    </div>
  `;
  eventsView.classList.add("hidden");
  detailView.classList.remove("hidden");
  window.scrollTo({ top: 0, behavior: "smooth" });
  document.getElementById("buyButton").addEventListener("click", () => {
    alert("A tela de compra de ingressos será conectada nesta etapa do projeto.");
  });
}

function showEvents() {
  detailView.classList.add("hidden");
  eventsView.classList.remove("hidden");
  window.scrollTo({ top: 0, behavior: "smooth" });
}

document.getElementById("backButton").addEventListener("click", showEvents);
document.getElementById("brandHome").addEventListener("click", e => { e.preventDefault(); showEvents(); });
document.getElementById("cartButton").addEventListener("click", () => {
  alert("A tela Meu carrinho será integrada em outra etapa do projeto.");
});
document.getElementById("eventCount").textContent = String(events.length).padStart(2, "0");
renderEvents();