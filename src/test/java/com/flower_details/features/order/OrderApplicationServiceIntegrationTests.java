package com.flower_details.features.order;

import com.flower_details.features.cart.application.dto.command.AddCartItemCommand;
import com.flower_details.features.cart.application.usecase.AddCartItemUseCase;
import com.flower_details.features.cart.application.usecase.GetCartUseCase;
import com.flower_details.features.category.domain.model.Category;
import com.flower_details.features.category.domain.repository.CategoryRepository;
import com.flower_details.features.order.application.dto.command.CreateOrderCommand;
import com.flower_details.features.order.application.dto.view.OrderView;
import com.flower_details.features.order.application.dto.view.OrderAuditView;
import com.flower_details.features.order.application.usecase.CreateOrderUseCase;
import com.flower_details.features.order.application.usecase.PatchOrderAssignmentUseCase;
import com.flower_details.features.order.application.usecase.PatchOrderCancellationUseCase;
import com.flower_details.features.order.application.usecase.PatchOrderStatusUseCase;
import com.flower_details.features.order.application.usecase.RetrieveOrdersUseCase;
import com.flower_details.features.order.domain.model.FulfillmentType;
import com.flower_details.features.order.domain.model.OrderStatus;
import com.flower_details.features.product.domain.model.Product;
import com.flower_details.features.product.domain.repository.ProductRepository;
import com.flower_details.features.users.domain.model.User;
import com.flower_details.features.users.domain.model.Person;
import com.flower_details.features.users.domain.model.UserRole;
import com.flower_details.features.users.domain.repository.PersonRepository;
import com.flower_details.features.users.domain.repository.UserRepository;
import com.flower_details.shared.domain.DomainException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class OrderApplicationServiceIntegrationTests {

	@Autowired
	private CreateOrderUseCase createOrderUseCase;

	@Autowired
	private RetrieveOrdersUseCase retrieveOrdersUseCase;

	@Autowired
	private PatchOrderAssignmentUseCase patchOrderAssignmentUseCase;

	@Autowired
	private PatchOrderStatusUseCase patchOrderStatusUseCase;

	@Autowired
	private PatchOrderCancellationUseCase patchOrderCancellationUseCase;

	@Autowired
	private AddCartItemUseCase addCartItemUseCase;

	@Autowired
	private GetCartUseCase getCartUseCase;

	@Autowired
	private CategoryRepository categoryRepository;

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PersonRepository personRepository;

	@Test
	@Transactional
	void createsAnOrderWithPriceSnapshotAndOnlyItsOperatorCanAdvanceIt() {
		String suffix = UUID.randomUUID().toString();
		User customer = userRepository.save(User.registerCustomer("customer-" + suffix + "@flowerdetails.test", "hash"));
		User admin = userRepository.save(User.createStaff("admin-" + suffix + "@flowerdetails.test", "hash", UserRole.ADMIN));
		User assignedOperator = userRepository.save(User.createStaff("operator-a-" + suffix + "@flowerdetails.test", "hash", UserRole.OPERATOR));
		User anotherOperator = userRepository.save(User.createStaff("operator-b-" + suffix + "@flowerdetails.test", "hash", UserRole.OPERATOR));
		for (User user : new User[]{customer, admin, assignedOperator, anotherOperator}) {
			personRepository.save(Person.create(user.id(), "Usuario", "De prueba", null, null));
		}
		Category category = categoryRepository.save(Category.create("Pedidos " + suffix, "Categoria de prueba", true));
		Product product = productRepository.save(Product.create(
				category.id(), "Ramo " + suffix, "Detalle de prueba", new BigDecimal("24.50"), true
		));

		addCartItemUseCase.execute(customer.id(), new AddCartItemCommand(product.id(), 2));
		OrderView order = createOrderUseCase.execute(customer.id(), new CreateOrderCommand(
				FulfillmentType.PICKUP, "Cliente", "0999999999", null, "Sin envoltura adicional", true, "2026-10-22"
		));

		assertThat(order.status()).isEqualTo(OrderStatus.GENERATED);
		assertThat(order.total()).isEqualByComparingTo("49.00");
		assertThat(order.items()).singleElement().satisfies(item -> {
			assertThat(item.unitPrice()).isEqualByComparingTo("24.50");
			assertThat(item.subtotal()).isEqualByComparingTo("49.00");
		});
		assertThat(getCartUseCase.execute(customer.id()).items()).isEmpty();

		patchOrderAssignmentUseCase.execute(order.id(), assignedOperator.id(), UserRole.OPERATOR, null);
		assertThatThrownBy(() -> patchOrderAssignmentUseCase.execute(
				order.id(), anotherOperator.id(), UserRole.OPERATOR, null
		)).isInstanceOf(DomainException.class);
		assertThatThrownBy(() -> patchOrderStatusUseCase.execute(
				order.id(), anotherOperator.id(), UserRole.OPERATOR, OrderStatus.IN_PREPARATION
		)).isInstanceOf(DomainException.class);

		OrderView inPreparation = patchOrderStatusUseCase.execute(
				order.id(), assignedOperator.id(), UserRole.OPERATOR, OrderStatus.IN_PREPARATION
		);
		assertThat(inPreparation.status()).isEqualTo(OrderStatus.IN_PREPARATION);
		patchOrderCancellationUseCase.execute(order.id(), admin.id(), UserRole.ADMIN, "Cliente solicito cancelar el pedido");

		assertThat(retrieveOrdersUseCase.auditTrail(order.id(), customer.id(), UserRole.CUSTOMER))
				.extracting(OrderAuditView::action)
				.containsExactly(
						com.flower_details.features.order.domain.model.OrderAuditAction.CREATED,
						com.flower_details.features.order.domain.model.OrderAuditAction.ASSIGNED,
						com.flower_details.features.order.domain.model.OrderAuditAction.STATUS_CHANGED,
						com.flower_details.features.order.domain.model.OrderAuditAction.CANCELLED
				);
	}
}
