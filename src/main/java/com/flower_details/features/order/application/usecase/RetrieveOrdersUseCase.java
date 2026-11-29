package com.flower_details.features.order.application.usecase;

import com.flower_details.features.order.application.dto.query.OrderSearchQuery;
import com.flower_details.features.order.application.dto.view.OrderAuditView;
import com.flower_details.features.order.application.dto.view.OrderView;
import com.flower_details.features.order.application.exception.OrderNotFoundException;
import com.flower_details.features.order.domain.model.Order;
import com.flower_details.features.order.domain.model.OrderItem;
import com.flower_details.features.order.domain.model.OrderStatus;
import com.flower_details.features.order.domain.repository.OrderAuditRepository;
import com.flower_details.features.order.domain.repository.OrderItemRepository;
import com.flower_details.features.order.domain.repository.OrderRepository;
import com.flower_details.features.order.application.dto.view.AssignedOperatorView;
import com.flower_details.features.users.domain.model.Person;
import com.flower_details.features.users.domain.model.UserRole;
import com.flower_details.features.users.domain.repository.PersonRepository;
import com.flower_details.shared.domain.pagination.PageRequest;
import com.flower_details.shared.domain.pagination.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RetrieveOrdersUseCase {

	private final OrderRepository orderRepository;
	private final OrderItemRepository orderItemRepository;
	private final OrderAuditRepository orderAuditRepository;
	private final PersonRepository personRepository;

	@Transactional(readOnly = true)
	public PageResult<OrderView> mine(Long customerId, OrderSearchQuery query, PageRequest pageRequest) {
		return toViews(orderRepository.search(query.toCriteriaForCustomer(customerId), pageRequest));
	}

	@Transactional(readOnly = true)
	public PageResult<OrderView> all(Long requesterId, UserRole role, OrderSearchQuery query, PageRequest pageRequest) {
		return toViews(orderRepository.search(
				role == UserRole.OPERATOR ? query.toCriteriaForOperator(requesterId) : query.toCriteria(),
				pageRequest
		));
	}

	@Transactional(readOnly = true)
	public OrderView byId(Long id, Long requesterId, UserRole role) {
		Order order = findOrder(id);
		ensureCanView(order, requesterId, role);
		return toView(order, orderItemRepository.findByOrderIds(List.of(order.id())), peopleByOperatorId(List.of(order)));
	}

	@Transactional(readOnly = true)
	public List<OrderAuditView> auditTrail(Long id, Long requesterId, UserRole role) {
		Order order = findOrder(id);
		ensureCanView(order, requesterId, role);
		return orderAuditRepository.findByOrderId(order.id()).stream().map(OrderAuditView::from).toList();
	}

	private Order findOrder(Long id) {
		return orderRepository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
	}

	private void ensureCanView(Order order, Long requesterId, UserRole role) {
		if (role == UserRole.CUSTOMER && !order.customerId().equals(requesterId)) {
			throw new OrderNotFoundException(order.id());
		}
		if (role == UserRole.OPERATOR) {
			boolean isAssignedToAnotherOperator = order.assignedOperatorId() != null && !order.assignedOperatorId().equals(requesterId);
			boolean isUnassignedAndNotGenerated = order.assignedOperatorId() == null && order.status() != OrderStatus.GENERATED;
			if (isAssignedToAnotherOperator || isUnassignedAndNotGenerated) {
				throw new OrderNotFoundException(order.id());
			}
		}
	}

	private PageResult<OrderView> toViews(PageResult<Order> page) {
		Map<Long, List<OrderItem>> itemsByOrderId = orderItemRepository.findByOrderIds(
				page.items().stream().map(Order::id).toList()
		).stream().collect(Collectors.groupingBy(OrderItem::orderId));
		Map<Long, Person> peopleByOperatorId = peopleByOperatorId(page.items());
		return page.map(order -> toView(order, itemsByOrderId.getOrDefault(order.id(), List.of()), peopleByOperatorId));
	}

	private Map<Long, Person> peopleByOperatorId(List<Order> orders) {
		return personRepository.findByUserIds(orders.stream()
				.map(Order::assignedOperatorId)
				.filter(java.util.Objects::nonNull)
				.distinct()
				.toList())
				.stream()
				.collect(Collectors.toMap(Person::userId, person -> person));
	}

	private OrderView toView(Order order, List<OrderItem> items, Map<Long, Person> peopleByOperatorId) {
		Person operator = peopleByOperatorId.get(order.assignedOperatorId());
		AssignedOperatorView assignedOperator = operator == null ? null : new AssignedOperatorView(
				operator.userId(), operator.names(), operator.lastNames()
		);
		return OrderView.from(order, items, assignedOperator);
	}
}
